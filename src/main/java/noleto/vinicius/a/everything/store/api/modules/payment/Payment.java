package noleto.vinicius.a.everything.store.api.modules.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import noleto.vinicius.a.everything.store.api.modules.order.Order;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * Cobrança Pix de um pedido, espelho da cobrança no PSP (a fonte da verdade). O `txid` sai do ID do pedido: mesmo
 * que a resposta da criação se perca, sabemos qual cobrança consultar ou cancelar. Só {@code ApplyChargeStatus} muda o
 * status a partir do que o PSP diz.
 */
@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Convert(converter = PaymentMethod.Converter.class)
    @Column(nullable = false)
    private PaymentMethod method;

    @Convert(converter = PaymentStatus.Converter.class)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(nullable = false, unique = true, length = 35)
    private String txid;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(name = "expires_in", nullable = false)
    private int expiresIn;

    @Column(name = "payer_name")
    private String payerName;

    @Column(name = "payer_document")
    private String payerDocument;

    @Column(name = "qr_code", columnDefinition = "text")
    private String qrCode;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "e2e_id")
    private String e2eId;

    /** Último problema ao falar com o PSP (código interno, para o log e o suporte; não vai para a tela). */
    @Column(name = "last_error")
    private String lastError;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Payment(Order order, long amountCents, int expiresIn, String payerName, String payerDocument, Instant now) {
        this.order = order;
        this.method = PaymentMethod.PIX;
        this.status = PaymentStatus.CREATING;
        this.txid = txidOf(order.getId());
        this.amountCents = amountCents;
        this.expiresIn = expiresIn;
        this.payerName = payerName;
        this.payerDocument = payerDocument;
        this.expiresAt = now.plusSeconds(expiresIn);
    }

    /** O txid da cobrança do pedido: o UUID sem hífens (32 caracteres alfanuméricos, dentro dos 26 a 35 do Pix). */
    public static String txidOf(UUID orderId) {
        return orderId.toString().replace("-", "");
    }

    public boolean isOpen() {
        return status == PaymentStatus.CREATING || status == PaymentStatus.PENDING;
    }

    /** O PSP confirmou a cobrança: guarda o copia e cola e o vencimento dele. */
    public void markPending(String qrCode, Instant expiresAt) {
        this.status = PaymentStatus.PENDING;
        this.qrCode = qrCode;
        if (expiresAt != null) {
            this.expiresAt = expiresAt;
        }
        this.lastError = null;
    }

    public void markPaid(Instant paidAt, String e2eId, String qrCode) {
        this.status = PaymentStatus.PAID;
        this.paidAt = paidAt;
        this.e2eId = e2eId;
        if (qrCode != null) {
            this.qrCode = qrCode;
        }
        this.lastError = null;
    }

    /** `expired` ou `cancelled`. */
    public void close(PaymentStatus closedStatus) {
        this.status = closedStatus;
    }

    /** Última consulta ao PSP (ou tentativa), com o problema dela; null quando deu certo. */
    public void synced(Instant at, String error) {
        this.lastSyncedAt = at;
        this.lastError = error;
    }
}
