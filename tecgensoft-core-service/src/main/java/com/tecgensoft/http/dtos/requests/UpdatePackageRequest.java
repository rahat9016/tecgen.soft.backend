package com.tecgensoft.http.dtos.requests;

import com.tecgensoft.service.enums.BillingPeriod;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class UpdatePackageRequest {

    @NotBlank
    private String displayName;

    private String description;

    private BillingPeriod billingPeriod;

    @NotBlank
    @Pattern(regexp = "[A-Z]{3}")
    private String currency;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal price;

    private Boolean active;

    private Boolean availableForSale;

    @ArraySchema(
            arraySchema = @Schema(description = "Optional new images, appended after the existing ones. "
                    + "Max 10 per package in total."),
            schema = @Schema(type = "string", format = "binary"))
    private List<MultipartFile> images;

    @ArraySchema(
            arraySchema = @Schema(description = "Optional image keys (from the response's images[].key) to remove."),
            schema = @Schema(type = "string", example = "public/packages/images/0b6f3c1e-....webp"))
    private List<String> removeImages;
}
