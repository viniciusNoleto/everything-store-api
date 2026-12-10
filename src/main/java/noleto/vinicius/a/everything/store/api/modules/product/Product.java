package noleto.vinicius.a.everything.store.api.modules.product;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Produto exibido no catálogo. Os {@link ProductAttribute atributos} são os eixos de variação (ex.: Cor, Tamanho),
 * cada um com as suas opções; o que se compra é uma {@link ProductVariant}, que escolhe uma opção de cada atributo.
 * Produto sem atributos tem uma única variante.
 */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
public class Product {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false)
    private String name;

    /** Fixos depois da criação (só ganham opções novas): mudar os eixos invalidaria as variantes existentes. */
    @Setter(AccessLevel.NONE)
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<ProductAttribute> attributes = new ArrayList<>();

    @Setter(AccessLevel.NONE)
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ProductVariant> variants = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Product(String name) {
        this.name = name;
    }

    /** Acrescenta o atributo no fim (posição = quantidade atual). */
    public ProductAttribute addAttribute(String name) {
        ProductAttribute attribute = new ProductAttribute(this, name, attributes.size());
        attributes.add(attribute);
        return attribute;
    }

    public void addVariant(ProductVariant variant) {
        variant.setProduct(this);
        variants.add(variant);
    }

    /** Outra variante (que não `exceptId`, null = nenhuma) já escolhe essa combinação de opções? */
    public boolean hasVariantWith(Map<UUID, UUID> attributes, UUID exceptId) {
        return variants.stream()
            .filter(variant -> exceptId == null || !exceptId.equals(variant.getId()))
            .anyMatch(variant -> variant.getAttributes().equals(attributes));
    }

    public void removeVariant(ProductVariant variant) {
        variants.remove(variant);
    }
}
