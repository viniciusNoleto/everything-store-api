package noleto.vinicius.a.everything.store.api.modules.product;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Eixo de variação de um produto (ex.: Cor), com as opções disponíveis nele (ex.: Azul, Vermelho). */
@Entity
@Table(name = "product_attributes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductAttribute {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 50)
    private String name;

    /** Ordem de exibição no produto, a partir de 0. */
    @Column(nullable = false)
    private int position;

    @OneToMany(mappedBy = "attribute", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<ProductAttributeOption> options = new ArrayList<>();

    ProductAttribute(Product product, String name, int position) {
        this.product = product;
        this.name = name;
        this.position = position;
    }

    /** Acrescenta a opção no fim. */
    public ProductAttributeOption addOption(String label) {
        int position = options.stream().mapToInt(ProductAttributeOption::getPosition).max().orElse(-1) + 1;
        ProductAttributeOption option = new ProductAttributeOption(this, label, position);
        options.add(option);
        return option;
    }
}
