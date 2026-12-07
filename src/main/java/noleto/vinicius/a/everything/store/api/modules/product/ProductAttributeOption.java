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

/** Um valor possível de um atributo (ex.: Azul, em Cor). `position` só ordena a exibição. */
@Entity
@Table(name = "product_attribute_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductAttributeOption {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attribute_id", nullable = false)
    private ProductAttribute attribute;

    @Column(nullable = false, length = 100)
    private String label;

    @Column(nullable = false)
    private int position;

    ProductAttributeOption(ProductAttribute attribute, String label, int position) {
        this.attribute = attribute;
        this.label = label;
        this.position = position;
    }
}
