package noleto.vinicius.a.everything.store.api.modules.product.dto;

import noleto.vinicius.a.everything.store.api.modules.product.ProductVariantImage;

import java.util.UUID;

public record ImageResponse(UUID id, String url) {

    public static ImageResponse from(ProductVariantImage image) {
        return new ImageResponse(image.getId(), image.getUrl());
    }
}
