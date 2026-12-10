package noleto.vinicius.a.everything.store.api.modules.product;

import noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

/**
 * Atributos, opções e variantes carregam sob demanda, em lotes (`hibernate.default_batch_fetch_size`):
 * buscar tudo num join só multiplicaria as linhas (atributos × opções × variantes).
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    /**
     * Vitrine: um item por produto com a faixa de preço e o estoque disponível somado das variantes.
     * A capa é a primeira imagem da primeira variante (ordem de criação) que tem imagem.
     * `pattern` já vem em minúsculas, com `%`/`_` escapados por `!`. Sem estoque vão para o fim; dentro de cada grupo, IDs v7: `id desc` = mais novos primeiro.
     */
    @Query(
        value = """
            select new noleto.vinicius.a.everything.store.api.modules.product.dto.ProductSummaryResponse(
                p.id, p.name,
                (select i.url from ProductVariantImage i join i.variant iv where iv.product = p order by iv.id, i.position limit 1),
                min(v.price), max(v.price), coalesce(sum(v.availableStock), 0), count(v)
            )
            from Product p left join p.variants v
            where lower(p.name) like :pattern escape '!'
            group by p.id, p.name
            order by case when coalesce(sum(v.availableStock), 0) > 0 then 0 else 1 end, p.id desc
            """,
        countQuery = "select count(p) from Product p where lower(p.name) like :pattern escape '!'"
    )
    Page<ProductSummaryResponse> findSummaries(String pattern, Pageable pageable);
}
