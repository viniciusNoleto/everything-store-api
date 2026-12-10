package noleto.vinicius.a.everything.store.api.modules.payment.commands;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import noleto.vinicius.a.everything.store.api.modules.order.Order;
import noleto.vinicius.a.everything.store.api.modules.payment.Payment;
import noleto.vinicius.a.everything.store.api.modules.payment.PaymentStatus;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.CreateChargeCommand;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.GatewayCharge;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGateway;
import noleto.vinicius.a.everything.store.api.modules.payment.gateway.PixGatewayException;
import org.springframework.stereotype.Component;

/**
 * Cria no PSP a cobrança de um pagamento `creating`. Fora de transação (não segura o banco esperando a rede) e
 * idempotente: a `Idempotency-Key` é o txid, então repetir depois de um timeout devolve a mesma cobrança. Falhou →
 * anota o erro e lança {@link PixGatewayException}; o pagamento continua `creating` e a conciliação tenta de novo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CreatePixCharge {

    private final PixGateway gateway;
    private final ApplyChargeStatus applyChargeStatus;
    private final RecordGatewayFailure recordGatewayFailure;

    public void handle(Payment payment) {
        if (payment.getStatus() != PaymentStatus.CREATING) {
            return;
        }

        GatewayCharge charge;

        try {
            charge = gateway.createCharge(new CreateChargeCommand(
                payment.getTxid(),
                payment.getAmountCents(),
                payment.getExpiresIn(),
                "Pedido " + Order.codeOf(payment.getOrder().getId()) + " — Everything Store",
                payment.getOrder().getId().toString(),
                payment.getPayerName(),
                payment.getPayerDocument()
            ));
        } catch (PixGatewayException exception) {
            if (exception.status() == 409) {
                // txid já usado sem a mesma Idempotency-Key: a cobrança existe; o que vale é o que o PSP tem.
                log.warn("payment.create_conflict txid={} code={}", payment.getTxid(), exception.code());
                gateway.findCharge(payment.getTxid()).ifPresent(applyChargeStatus::handle);
                return;
            }

            log.warn("payment.create_failed txid={} error={}", payment.getTxid(), exception.summary());
            recordGatewayFailure.handle(payment.getTxid(), exception.summary());
            throw exception;
        }

        applyChargeStatus.handle(charge);
    }
}
