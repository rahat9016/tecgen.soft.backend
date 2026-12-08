package com.tecgensoft.mapper;

import com.tecgensoft.jpa.daos.SubscriptionDao;
import com.tecgensoft.service.entities.Subscription;
import com.tecgensoft.service.enums.SubscriptionStatus;

import java.time.Instant;

public final class SubscriptionMapper {
    private SubscriptionMapper() { }

    public static Subscription toEntity(SubscriptionDao dao) {
        return Subscription.builder()
                .id(dao.getId())
                .organizationId(dao.getOrganization().getId())
                .packageId(dao.getPackageDao().getId())
                .packageCode(dao.getPackageDao().getCode())
                .packageVersion(dao.getPackageDao().getVersion())
                .product(dao.getProduct())
                .status(effectiveStatus(dao, Instant.now()))
                .billingPeriod(dao.getBillingPeriod())
                .startsAt(dao.getStartsAt())
                .endsAt(dao.getEndsAt())
                .agreedPrice(dao.getAgreedPrice())
                .createdAt(dao.getCreatedAt())
                .isTrial(dao.isTrial())
                .trialStartDate(dao.getTrialStartDate())
                .trialEndDate(dao.getTrialEndDate())
                .activatedAt(dao.getActivatedAt())
                .cancelledAt(dao.getCancelledAt())
                .updatedAt(dao.getUpdatedAt())
                .build();
    }

    /** A running subscription whose end date has passed is reported as EXPIRED; the stored row keeps its status. */
    public static SubscriptionStatus effectiveStatus(SubscriptionDao dao, Instant now) {
        return isRunning(dao.getStatus()) && hasEnded(dao, now) ? SubscriptionStatus.EXPIRED : dao.getStatus();
    }

    public static boolean isRunning(SubscriptionStatus status) {
        return status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.TRIALING;
    }

    public static boolean hasEnded(SubscriptionDao dao, Instant now) {
        return dao.getEndsAt() != null && !dao.getEndsAt().isAfter(now);
    }
}
