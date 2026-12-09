package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Formas de entrega. A entrega em casa ainda não existe: fica desligada e o checkout mostra o aviso de indisponível.
 *
 * @param deliveryEnabled liga a entrega em casa (por enquanto sempre false)
 */
@ConfigurationProperties("app.fulfillment")
public record FulfillmentProperties(boolean deliveryEnabled) {
}
