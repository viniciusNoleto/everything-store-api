package noleto.vinicius.a.everything.store.api.modules.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Descrição longa de variantes de um produto: destaques, texto em seções, ficha técnica, conteúdo da embalagem,
 * garantia e peso. Sai num GET próprio, separado do produto; a variante aponta para ela por `description_id`.
 * As listas ficam em colunas jsonb (campos de uma palavra só, sem depender da estratégia de nomes do Jackson).
 */
@Entity
@Table(name = "product_descriptions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductDescription {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(nullable = false)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<Highlight> highlights;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<Section> sections;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<SpecificationGroup> specifications;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "package_contents", nullable = false, columnDefinition = "jsonb")
    private List<String> packageContents;

    @Column(length = 500)
    private String warranty;

    @Column(name = "weight_grams")
    private Integer weightGrams;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ProductDescription(UUID productId) {
        this.productId = productId;
    }

    public void replaceContent(
        String title,
        List<Highlight> highlights,
        List<Section> sections,
        List<SpecificationGroup> specifications,
        List<String> packageContents,
        String warranty,
        Integer weightGrams
    ) {
        this.title = title.trim();
        this.highlights = orEmpty(highlights);
        this.sections = orEmpty(sections);
        this.specifications = orEmpty(specifications);
        this.packageContents = orEmpty(packageContents);
        this.warranty = warranty == null || warranty.isBlank() ? null : warranty.trim();
        this.weightGrams = weightGrams;
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : List.copyOf(list);
    }

    /** Item do resumo "Sobre o produto": um título curto em negrito e a frase. */
    public record Highlight(@NotBlank @Size(max = 80) String title, @NotBlank @Size(max = 300) String text) {
    }

    /** Bloco da descrição. `title` null = parágrafo de abertura; `body` em parágrafos separados por linha em branco. */
    public record Section(@Size(max = 120) String title, @NotBlank @Size(max = 5000) String body) {
    }

    /** Grupo da ficha técnica (Características, Dimensões...). */
    public record SpecificationGroup(
        @NotBlank @Size(max = 80) String title,
        @NotEmpty @Size(max = 50) List<@Valid Specification> items
    ) {
    }

    public record Specification(@NotBlank @Size(max = 80) String label, @NotBlank @Size(max = 255) String value) {
    }
}
