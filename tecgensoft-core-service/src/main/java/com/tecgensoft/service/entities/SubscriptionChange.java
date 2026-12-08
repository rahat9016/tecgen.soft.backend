package com.tecgensoft.service.entities;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/** Requested change to an organization's subscription. A null field keeps the current value. */
@Builder
public record SubscriptionChange(
        UUID packageId,
        Boolean isFreeTrial,
        Instant startsAt,
        Instant endsAt
) {
    public boolean isEmpty() {
        return packageId == null && isFreeTrial == null && startsAt == null && endsAt == null;
    }
}
