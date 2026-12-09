package noleto.vinicius.a.everything.store.api.modules.payment.gateway;

import java.util.Optional;

/**
 * As chamadas da loja ao PSP Pix. A implementação de verdade é {@link HttpPixGateway}; os testes trocam por uma de
 * mentira. Falha de rede, timeout e 5xx viram {@link PixGatewayException}.
 */
public interface PixGateway {

    /**
     * Cria a cobrança. Idempotente pela `Idempotency-Key` (o txid): repetir depois de uma resposta perdida devolve a
     * mesma cobrança.
     */
    GatewayCharge createCharge(CreateChargeCommand command);

    /** A cobrança no PSP (fonte da verdade); vazio se ela não existe lá. */
    Optional<GatewayCharge> findCharge(String txid);

    CancelChargeResult cancelCharge(String txid);
}
