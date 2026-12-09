package noleto.vinicius.a.everything.store.api.modules.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

/** Imagem de uma variante (só a URL). `position` ordena a galeria, a partir de 0; a primeira é a capa. */
@Entity
@Table(name = "product_variant_images")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductVariantImage {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variant_id", nullable = false)
    private ProductVariant variant;

    @Column(nullable = false, length = 2048)
    private String url;

    @Column(nullable = false)
    private int position;

    ProductVariantImage(ProductVariant variant, String url, int position) {
        this.variant = variant;
        this.url = url;
        this.position = position;
    }
}
