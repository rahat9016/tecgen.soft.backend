package com.tecgensoft.service.entities;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SubscriptionSetup(
        UUID packageId,
        boolean isFreeTrial,
        Instant startsAt,
        Instant endsAt
) { }
