package noleto.vinicius.a.everything.store.api.modules.product;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Uma combinação comprável de um produto (ex.: Camiseta Azul M), com preço e estoque próprios.
 */
@Entity
@Table(name = "product_variants")
@Getter
@Setter
@NoArgsConstructor
public class ProductVariant {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Setter(AccessLevel.PACKAGE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /** ID do atributo → ID da opção escolhida nele; uma entrada por atributo do produto. */
    @Setter(AccessLevel.NONE)
    @ElementCollection
    @CollectionTable(name = "product_variant_attributes", joinColumns = @JoinColumn(name = "variant_id"))
    @MapKeyColumn(name = "attribute_id")
    @Column(name = "option_id", nullable = false)
    private Map<UUID, UUID> attributes = new HashMap<>();

    /** Galeria da variante, na ordem de exibição (a primeira é a capa). */
    @Setter(AccessLevel.NONE)
    @OneToMany(mappedBy = "variant", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<ProductVariantImage> images = new ArrayList<>();

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    /** {@link ProductDescription} do mesmo produto (a FK composta garante); null = sem descrição. */
    @Column(name = "description_id")
    private UUID descriptionId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ProductVariant(Map<UUID, UUID> attributes, BigDecimal price, int stock, List<String> imageUrls) {
        this.attributes.putAll(attributes);
        setPrice(price);
        this.stock = stock;
        replaceImages(imageUrls);
    }

    /** Troca a galeria inteira pelas URLs, nessa ordem (a unicidade da posição é conferida só no commit). */
    public void replaceImages(List<String> imageUrls) {
        images.clear();

        for (String url : imageUrls) {
            images.add(new ProductVariantImage(this, url.trim(), images.size()));
        }
    }

    public void replaceAttributes(Map<UUID, UUID> attributes) {
        this.attributes.keySet().retainAll(attributes.keySet());
        this.attributes.putAll(attributes);
    }

    /** Sempre com 2 casas, como a coluna: a resposta da escrita bate com a da leitura (59.90, não 59.9). */
    public void setPrice(BigDecimal price) {
        this.price = price.setScale(2, RoundingMode.HALF_UP);
    }
}
