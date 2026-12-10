package noleto.vinicius.a.everything.store.api.modules.inventory;

import com.jayway.jsonpath.JsonPath;
import noleto.vinicius.a.everything.store.api.IntegrationTest;
import noleto.vinicius.a.everything.store.api.modules.inventory.commands.ExpireStockReservations;
import noleto.vinicius.a.everything.store.api.modules.payment.FakePixGateway;
import noleto.vinicius.a.everything.store.api.modules.payment.commands.ApplyChargeStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.GatewayCharge;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vários clientes ao mesmo tempo sobre as mesmas unidades. Cada cenário solta todas as threads juntas (um portão) e
 * confere as invariantes no banco: nunca reservar nem vender além do físico, nenhum 500 (deadlock, violação de
 * constraint) e cada pedido termina com a reserva coerente com o status dele.
 */
class StockConcurrencyTest extends IntegrationTest {

    static final String PICKUP_POINT = "01938f4e-6a00-7000-8000-000000000001";
    static final String CHECKOUT = """
        {"fulfillment_method": "pickup", "pickup_point_id": "%s"}
        """.formatted(PICKUP_POINT);

    @Autowired
    FakePixGateway gateway;

    @Autowired
    ApplyChargeStatus applyChargeStatus;

    @Autowired
    ExpireStockReservations expireStockReservations;

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        gateway.reset();
        admin = adminToken();
    }

    /** Roda todas as tarefas ao mesmo tempo: cada thread espera o portão abrir antes de começar. */
    static <T> List<T> race(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch gate = new CountDownLatch(1);

        try {
            List<Future<T>> futures = new ArrayList<>();

            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    gate.await();
                    return task.call();
                }));
            }

            ready.await();
            gate.countDown();

            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Clientes com o carrinho pronto: cada um com `quantity` de cada variante, na ordem dada. */
    List<String> customers(String prefix, int count, int quantity, String... variants) throws Exception {
        List<String> tokens = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            String token = cookie(register(prefix + i + "@example.com"), ACCESS_COOKIE);

            for (String variant : variants) {
                perform(post("/api/cart/items"), token, """
                    {"variant_id": "%s", "quantity": %d}
                    """.formatted(variant, quantity)).andExpect(status().isOk());
            }

            tokens.add(token);
        }

        return tokens;
    }

    MockHttpServletResponse checkout(String token) throws Exception {
        return perform(post("/api/orders"), token, CHECKOUT).andReturn().getResponse();
    }

    static String orderId(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    static Map<Integer, Long> countByStatus(List<MockHttpServletResponse> responses) {
        return responses.stream().collect(Collectors.groupingBy(MockHttpServletResponse::getStatus, Collectors.counting()));
    }

    int sumReservations(String variant, String status) {
        return jdbc.queryForObject(
            "select coalesce(sum(quantity), 0) from stock_reservations where variant_id = ?::uuid and status = ?",
            Integer.class, variant, status);
    }

    GatewayCharge charge(String orderId, String status) {
        String txid = orderId.replace("-", "");
        long amount = jdbc.queryForObject("select amount_cents from payments where txid = ?", Long.class, txid);
        boolean paid = "paid".equals(status);
        return new GatewayCharge(txid, status, amount, "BRCODE" + txid, Instant.now().plusSeconds(900),
            paid ? Instant.now() : null, paid ? "E" + txid.substring(0, 31) : null);
    }

    /** Nada vendido além do físico inicial, e o físico de agora é o inicial menos o que foi pago. */
    void assertNoOversell(String variant, int initialStock) {
        int committed = sumReservations(variant, "committed");
        int active = jdbc.queryForObject(
            "select coalesce(sum(quantity), 0) from stock_reservations where variant_id = ?::uuid and status = 'active' and expires_at > now()",
            Integer.class, variant);
        int paidUnits = jdbc.queryForObject("""
            select coalesce(sum(oi.quantity), 0) from order_items oi join orders o on o.id = oi.order_id
            where oi.variant_id = ?::uuid and o.status = 'paid'
            """, Integer.class, variant);

        assertThat(committed).isEqualTo(paidUnits);
        assertThat(onHandStock(variant)).isEqualTo(initialStock - committed);
        assertThat(active).isLessThanOrEqualTo(onHandStock(variant));
    }

    @Test
    void manyCustomersRacingForTheLastUnitsReserveExactlyTheStock() throws Exception {
        String variant = createSimpleProduct(admin, "Edição limitada", "99.90", 5);
        List<String> tokens = customers("cliente", 30, 1, variant);

        List<MockHttpServletResponse> responses = race(tokens.stream()
            .<Callable<MockHttpServletResponse>>map(token -> () -> checkout(token)).toList());

        assertThat(countByStatus(responses)).containsOnly(Map.entry(201, 5L), Map.entry(409, 25L));
        assertThat(sumReservations(variant, "active")).isEqualTo(5);
        assertThat(onHandStock(variant)).isEqualTo(5);
        assertThat(availableStock(variant)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from orders", Integer.class)).isEqualTo(5);
        // Quem perdeu continua com o carrinho; quem ganhou ficou com ele vazio.
        assertThat(jdbc.queryForObject("select count(*) from cart_items", Integer.class)).isEqualTo(25);
    }

    @Test
    void quantitiesThatDoNotDivideTheStockNeverOverbook() throws Exception {
        String variant = createSimpleProduct(admin, "Par de meias", "15.00", 7);
        List<String> tokens = customers("cliente", 20, 2, variant);

        List<MockHttpServletResponse> responses = race(tokens.stream()
            .<Callable<MockHttpServletResponse>>map(token -> () -> checkout(token)).toList());

        // 3 pedidos de 2 (6 unidades); a 7ª sozinha não cobre ninguém.
        assertThat(countByStatus(responses)).containsOnly(Map.entry(201, 3L), Map.entry(409, 17L));
        assertThat(sumReservations(variant, "active")).isEqualTo(6);
        assertThat(availableStock(variant)).isEqualTo(1);
    }

    @Test
    void cartsWithTheSameItemsInOppositeOrderDoNotDeadlock() throws Exception {
        String mug = createSimpleProduct(admin, "Caneca", "20.00", 100);
        String plate = createSimpleProduct(admin, "Prato", "30.00", 100);
        List<String> mugFirst = customers("cliente", 10, 1, mug, plate);
        List<String> plateFirst = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            String token = cookie(register("inverso" + i + "@example.com"), ACCESS_COOKIE);
            perform(post("/api/cart/items"), token, "{\"variant_id\": \"%s\", \"quantity\": 1}".formatted(plate)).andExpect(status().isOk());
            perform(post("/api/cart/items"), token, "{\"variant_id\": \"%s\", \"quantity\": 1}".formatted(mug)).andExpect(status().isOk());
            plateFirst.add(token);
        }

        List<Callable<MockHttpServletResponse>> tasks = new ArrayList<>();
        mugFirst.forEach(token -> tasks.add(() -> checkout(token)));
        plateFirst.forEach(token -> tasks.add(() -> checkout(token)));

        List<MockHttpServletResponse> responses = race(tasks);

        assertThat(countByStatus(responses)).containsOnly(Map.entry(201, 20L));
        assertThat(availableStock(mug)).isEqualTo(80);
        assertThat(availableStock(plate)).isEqualTo(80);
    }

    @Test
    void aDoubleClickOnCheckoutCreatesASingleOrder() throws Exception {
        String variant = createSimpleProduct(admin, "Cadeira", "300.00", 10);
        String token = customers("cliente", 1, 2, variant).getFirst();

        List<MockHttpServletResponse> responses = race(List.of(
            () -> checkout(token), () -> checkout(token), () -> checkout(token), () -> checkout(token), () -> checkout(token)
        ));

        assertThat(countByStatus(responses)).containsOnly(Map.entry(201, 1L), Map.entry(422, 4L));
        assertThat(jdbc.queryForObject("select count(*) from orders", Integer.class)).isEqualTo(1);
        assertThat(sumReservations(variant, "active")).isEqualTo(2);
        assertThat(availableStock(variant)).isEqualTo(8);
    }

    @Test
    void paidAndExpiredVerdictsArrivingTogetherSettleEachOrderOneWayOnly() throws Exception {
        String variant = createSimpleProduct(admin, "Fone", "150.00", 10);
        List<String> tokens = customers("cliente", 10, 1, variant);
        List<String> orders = new ArrayList<>();
        for (String token : tokens) {
            orders.add(orderId(checkout(token)));
        }

        // Webhooks fora de ordem: "pago" e "expirado" do mesmo pedido chegando juntos.
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (String orderId : orders) {
            tasks.add(() -> applyChargeStatus.handle(charge(orderId, "paid")));
            tasks.add(() -> applyChargeStatus.handle(charge(orderId, "expired")));
        }
        race(tasks);

        for (String orderId : orders) {
            String orderStatus = jdbc.queryForObject("select status from orders where id = ?::uuid", String.class, orderId);
            String reservation = jdbc.queryForObject("select status from stock_reservations where order_id = ?::uuid", String.class, orderId);

            assertThat(orderStatus).isIn("paid", "expired");
            assertThat(reservation).isEqualTo("paid".equals(orderStatus) ? "committed" : "expired");
        }

        assertThat(sumReservations(variant, "active")).isZero();
        assertNoOversell(variant, 10);
    }

    @Test
    void theExpirySweepRacingPaymentsNeverLosesNorDoublesUnits() throws Exception {
        String variant = createSimpleProduct(admin, "Mochila", "200.00", 10);
        List<String> tokens = customers("cliente", 10, 1, variant);
        List<String> orders = new ArrayList<>();
        for (String token : tokens) {
            orders.add(orderId(checkout(token)));
        }

        // Todas no limite do prazo: o pagamento e a varredura disputam as mesmas reservas.
        jdbc.update("update stock_reservations set expires_at = now()");

        List<Callable<Object>> tasks = new ArrayList<>();
        for (String orderId : orders) {
            tasks.add(() -> applyChargeStatus.handle(charge(orderId, "paid")));
            tasks.add(expireStockReservations::handle);
        }
        race(tasks);

        // Ninguém mais tinha reservado: todo pagamento atrasado ainda encontra as unidades.
        assertThat(jdbc.queryForObject("select count(*) from orders where status = 'paid'", Integer.class)).isEqualTo(10);
        assertThat(sumReservations(variant, "committed")).isEqualTo(10);
        assertNoOversell(variant, 10);
    }

    @Test
    void abandonedCheckoutsReturnTheirUnitsToNewCustomersUnderLoad() throws Exception {
        int initial = 20;
        String variant = createSimpleProduct(admin, "Tênis", "400.00", initial);

        // Primeira onda: 30 clientes disputam 20 unidades.
        List<String> firstWave = customers("cliente", 30, 1, variant);
        List<MockHttpServletResponse> first = race(firstWave.stream()
            .<Callable<MockHttpServletResponse>>map(token -> () -> checkout(token)).toList());
        assertThat(countByStatus(first)).containsOnly(Map.entry(201, 20L), Map.entry(409, 10L));

        List<String> orders = new ArrayList<>();
        for (MockHttpServletResponse response : first) {
            if (response.getStatus() == 201) {
                orders.add(orderId(response));
            }
        }

        // 8 pagam, 4 cancelam, 8 abandonam (o prazo vence).
        List<String> paying = orders.subList(0, 8);
        List<String> cancelling = orders.subList(8, 12);
        List<String> abandoning = orders.subList(12, 20);
        abandoning.forEach(orderId ->
            jdbc.update("update stock_reservations set expires_at = now() - interval '1 second' where order_id = ?::uuid", orderId));

        cancelling.forEach(orderId -> applyChargeStatus.handle(charge(orderId, "cancelled")));

        // Segunda onda, ao mesmo tempo: os pagamentos, a varredura e 15 clientes novos atrás das 12 unidades que
        // voltaram (4 canceladas + 8 abandonadas). Pagar não muda o disponível: a unidade já estava reservada.
        List<String> secondWave = customers("novo", 15, 1, variant);

        List<Callable<Object>> tasks = new ArrayList<>();
        paying.forEach(orderId -> tasks.add(() -> applyChargeStatus.handle(charge(orderId, "paid"))));
        tasks.add(expireStockReservations::handle);
        secondWave.forEach(token -> tasks.add(() -> checkout(token)));
        List<Object> results = race(tasks);

        List<MockHttpServletResponse> second = results.stream()
            .filter(MockHttpServletResponse.class::isInstance).map(MockHttpServletResponse.class::cast).toList();

        assertThat(countByStatus(second)).containsOnly(Map.entry(201, 12L), Map.entry(409, 3L));
        assertThat(sumReservations(variant, "committed")).isEqualTo(8);
        assertThat(sumReservations(variant, "active")).isEqualTo(12);
        assertThat(onHandStock(variant)).isEqualTo(initial - 8);
        assertThat(availableStock(variant)).isZero();
        assertNoOversell(variant, initial);

        // Os abandonados que pagarem agora não tiram as unidades de quem as reservou depois.
        abandoning.forEach(orderId -> applyChargeStatus.handle(charge(orderId, "paid")));
        assertThat(jdbc.queryForObject("select count(*) from orders where status = 'paid'", Integer.class)).isEqualTo(8);
        assertNoOversell(variant, initial);
    }
}
