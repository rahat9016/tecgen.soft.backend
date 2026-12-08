package com.tecgensoft.http.dtos.requests;

import com.tecgensoft.service.entities.SubscriptionPlan;
import com.tecgensoft.service.enums.ProductCode;
import com.tecgensoft.service.enums.BillingPeriod;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
public class CreatePackageRequest {

    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9_-]{2,60}")
    @Schema(description = "Package code. Stored uppercase.", example = "TURF_STARTER")
    private String code;

    @NotBlank
    @Size(max = 120)
    @Schema(example = "Turf Starter")
    private String displayName;

    @NotNull
    @Schema(example = "TURF")
    private ProductCode product;

    @Schema(description = "Defaults to MONTHLY.", example = "MONTHLY")
    private BillingPeriod billingPeriod;

    @Size(max = 2000)
    @Schema(example = "Single court, online booking")
    private String description;

    @NotBlank
    @Pattern(regexp = "[A-Z]{3}")
    @Schema(description = "ISO 4217 code.", example = "BDT")
    private String currency;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Schema(example = "1500.00")
    private BigDecimal price;

    @ArraySchema(
            arraySchema = @Schema(description = "Optional package images (jpg, jpeg, png, webp). Max 10 per package."),
            schema = @Schema(type = "string", format = "binary"))
    private List<MultipartFile> images;

    public SubscriptionPlan toEntity() {
        return SubscriptionPlan.builder()
                .code(code.trim().toUpperCase(Locale.ROOT))
                .displayName(displayName.trim())
                .product(product)
                .billingPeriod(billingPeriod == null ? BillingPeriod.MONTHLY : billingPeriod)
                .description(description == null ? null : description.trim())
                .currency(currency.trim().toUpperCase(Locale.ROOT))
                .price(price)
                .features(Set.of())
                .limits(Map.of())
                .images(List.of())
                .active(true)
                .availableForSale(true)
                .build();
    }
}
