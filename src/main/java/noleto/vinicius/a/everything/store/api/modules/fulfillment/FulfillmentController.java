package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import noleto.vinicius.a.everything.store.api.modules.fulfillment.dto.FulfillmentOptionResponse;
import noleto.vinicius.a.everything.store.api.modules.fulfillment.queries.ListFulfillmentOptions;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Formas de entrega (pública: é informação da loja). */
@RestController
@RequiredArgsConstructor
public class FulfillmentController {

    private final ListFulfillmentOptions listFulfillmentOptions;

    @GetMapping("/api/fulfillment-options")
    public List<FulfillmentOptionResponse> index() {
        return listFulfillmentOptions.handle();
    }
}
