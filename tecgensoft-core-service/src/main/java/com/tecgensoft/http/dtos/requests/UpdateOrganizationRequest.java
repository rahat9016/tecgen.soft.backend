package com.tecgensoft.http.dtos.requests;

import jakarta.validation.constraints.Size;
import com.tecgensoft.service.entities.Organization;
import com.tecgensoft.service.entities.SubscriptionChange;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.UUID;

/**
 * Partial update. packageId, isFreeTrial, startsAt and endsAt change the subscription and need a
 * platform admin (SUBSCRIPTION_ASSIGN); a field left out keeps its current value.
 */
public record UpdateOrganizationRequest(
        @Size(max = 255, message = "Organization name cannot exceed 255 characters")
        String name,
        String address,
        @Size(max = 30, message = "Phone number cannot exceed 30 characters")
        String phone,
        Boolean isActive,
        MultipartFile logo,
        @Schema(description = "Move the organization to another package of the same product. "
                + "Without startsAt/endsAt a new billing period starts now. Platform admin only.")
        UUID packageId,
        @Schema(description = "Mark the subscription as a free trial (price 0) or paid. Platform admin only.",
                example = "false")
        Boolean isFreeTrial,
        @Schema(description = "New subscription start; send together with endsAt to renew or extend. "
                + "A future start pauses access until then. Platform admin only.",
                example = "2027-01-23T00:00:00Z")
        Instant startsAt,
        @Schema(description = "New subscription end (must be in the future); send together with startsAt. "
                + "Access stops after this time. Platform admin only.",
                example = "2028-01-23T00:00:00Z")
        Instant endsAt
) {
    public Organization toEntity() {
        return Organization.builder()
                .name(name)
                .address(address)
                .phone(phone)
                .isActive(isActive)
                .build();
    }

    public SubscriptionChange toSubscriptionChange() {
        return SubscriptionChange.builder()
                .packageId(packageId)
                .isFreeTrial(isFreeTrial)
                .startsAt(startsAt)
                .endsAt(endsAt)
                .build();
    }
}
