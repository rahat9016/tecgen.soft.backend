package com.tecgensoft.http.dtos.responses;

import com.tecgensoft.service.entities.SubscriptionPlan;
import com.tecgensoft.service.enums.ProductCode;
import com.tecgensoft.service.enums.BillingPeriod;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public record PackageResponse(
        UUID id,
        String code,
        int version,
        String displayName,
        ProductCode product,
        BillingPeriod billingPeriod,
        String description,
        String currency,
        BigDecimal price,
        List<PackageImageResponse> images,
        boolean active,
        boolean availableForSale,
        Instant createdAt,
        Instant updatedAt
) {
    public PackageResponse(SubscriptionPlan value, Function<String, String> imageUrl) {
        this(value.id(), value.code(), value.version(), value.displayName(), value.product(), value.billingPeriod(),
                value.description(), value.currency(), value.price(),
                value.images().stream().map(key -> new PackageImageResponse(key, imageUrl.apply(key))).toList(),
                value.active(), value.availableForSale(), value.createdAt(), value.updatedAt());
    }
}
