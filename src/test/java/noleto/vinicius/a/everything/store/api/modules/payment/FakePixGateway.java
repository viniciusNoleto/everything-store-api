package noleto.vinicius.a.everything.store.api.modules.payment;

import noleto.vinicius.a.everything.store.api.modules.payment.gateway.CancelChargeResult;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.CreateChargeCommand;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.GatewayCharge;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGateway;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PSP de mentira dos testes (`@Primary` no lugar do {@code HttpPixGateway}): guarda as cobranças em memória, com o
 * mesmo comportamento do mocked-payment-gateway (idempotência pelo txid, só cancela pendente) e as falhas que os
 * cenários pedem (`outage`).
 */
@Primary
@Component
public class FakePixGateway implements PixGateway {

    private final Map<String, GatewayCharge> charges = new ConcurrentHashMap<>();
    private volatile boolean outage;
    private volatile int createCalls;

    public void reset() {
        charges.clear();
        outage = false;
        createCalls = 0;
    }

    public void outage(boolean value) {
        outage = value;
    }

    public int createCalls() {
        return createCalls;
    }

    public Optional<GatewayCharge> charge(String txid) {
        return Optional.ofNullable(charges.get(txid));
    }

    /** Simula o que a central faz: paga (valor exato), expira ou cancela. */
    public GatewayCharge settle(String txid, String status) {
        return charges.compute(txid, (key, charge) -> new GatewayCharge(
            key, status, charge.amount(), charge.qrCode(), charge.expiresAt(),
            "paid".equals(status) ? Instant.now() : null,
            "paid".equals(status) ? "E" + key.substring(0, 31) : null
        ));
    }

    @Override
    public GatewayCharge createCharge(CreateChargeCommand command) {
        failIfDown();
        createCalls++;
        return charges.computeIfAbsent(command.txid(), txid -> new GatewayCharge(
            txid, "pending", command.amount(), "00020101021226BRCODE" + txid,
            Instant.now().plusSeconds(command.expiresIn()), null, null
        ));
    }

    @Override
    public Optional<GatewayCharge> findCharge(String txid) {
        failIfDown();
        return Optional.ofNullable(charges.get(txid));
    }

    @Override
    public CancelChargeResult cancelCharge(String txid) {
        failIfDown();
        GatewayCharge charge = charges.get(txid);

        if (charge == null) {
            return CancelChargeResult.notFound();
        }

        if (!"pending".equals(charge.status())) {
            return CancelChargeResult.notPending();
        }

        return CancelChargeResult.cancelled(settle(txid, "cancelled"));
    }

    private void failIfDown() {
        if (outage) {
            throw new PixGatewayException(503, "gateway_unavailable", null);
        }
    }
}
