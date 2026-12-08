package com.tecgensoft.service;

import com.tecgensoft.common.exceptions.BadRequestException;
import com.tecgensoft.jpa.daos.OrganizationDao;
import com.tecgensoft.jpa.daos.PackageDao;
import com.tecgensoft.jpa.daos.SubscriptionDao;
import com.tecgensoft.jpa.repositories.OrganizationRepository;
import com.tecgensoft.jpa.repositories.PackageRepository;
import com.tecgensoft.jpa.repositories.SubscriptionRepository;
import com.tecgensoft.mapper.SubscriptionMapper;
import com.tecgensoft.service.entities.Subscription;
import com.tecgensoft.service.entities.SubscriptionChange;
import com.tecgensoft.service.entities.SubscriptionSetup;
import com.tecgensoft.service.enums.BillingPeriod;
import com.tecgensoft.service.enums.PackageFeatureCode;
import com.tecgensoft.service.enums.ProductCode;
import com.tecgensoft.service.enums.SubscriptionStatus;
import com.tecgensoft.service.exceptions.InvalidSubscriptionPeriodException;
import com.tecgensoft.service.exceptions.OrganizationNotFoundException;
import com.tecgensoft.service.exceptions.PackageNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Links an organization to a package. There is no billing: a subscription is created with the
 * organization and replaced when a platform admin changes the organization's package or period.
 * Access stops when the period ends (endsAt) or when the organization is deactivated.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SubscriptionService {
    private final OrganizationRepository organizationRepository;
    private final PackageRepository packageRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final OrganizationPermissionGranter permissionGranter;

    /** First subscription, created together with the organization. */
    public Subscription provisionInitialSubscription(
            OrganizationDao organization,
            SubscriptionSetup setup
    ) {
        if (!setup.endsAt().isAfter(setup.startsAt())) {
            throw new InvalidSubscriptionPeriodException();
        }

        PackageDao packageDao = packageRepository
                .findByIdAndActiveTrueAndAvailableForSaleTrue(setup.packageId())
                .orElseThrow(PackageNotFoundException::new);

        SubscriptionDao saved = subscriptionRepository.saveAndFlush(newSubscription(
                organization, packageDao, setup.isFreeTrial(), setup.startsAt(), setup.endsAt()
        ));
        permissionGranter.grantProductPermissions(organization.getId(), packageDao.getProduct());
        return SubscriptionMapper.toEntity(saved);
    }

    /**
     * Changes the organization's package, trial flag or period (renewal after endsAt, trial extension,
     * package switch). A null field keeps the current value; startsAt and endsAt are sent together.
     * A new package without dates starts a fresh billing period now.
     * The current record is closed (EXPIRED when its period already ended, otherwise REPLACED) and a new
     * ACTIVE record is inserted, so the history keeps every period. Nothing happens when nothing changes.
     */
    public Subscription changeSubscription(UUID organizationId, SubscriptionChange change) {
        if ((change.startsAt() == null) != (change.endsAt() == null)) {
            throw new BadRequestException("subscriptionDatesTogether");
        }

        OrganizationDao organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        SubscriptionDao current = subscriptionRepository
                .findAllByOrganization_IdOrderByCreatedAtDesc(organizationId).stream()
                .findFirst()
                .orElse(null);

        // 1. PACKAGE: KEEPING THE CURRENT ONE IS ALLOWED EVEN IF IT IS NO LONGER FOR SALE
        PackageDao packageDao = resolvePackage(change.packageId(), current);
        if (current != null && current.getProduct() != packageDao.getProduct()) {
            throw new BadRequestException("packageProductMismatch", current.getProduct(), packageDao.getProduct());
        }
        boolean packageChanged = current == null || !current.getPackageDao().getId().equals(packageDao.getId());

        // 2. PERIOD
        Instant now = Instant.now();
        Instant startsAt;
        Instant endsAt;
        if (change.startsAt() != null) {
            startsAt = change.startsAt();
            endsAt = change.endsAt();
        } else if (packageChanged) {
            startsAt = now;
            endsAt = periodEnd(now, packageDao.getBillingPeriod());
        } else {
            startsAt = current.getStartsAt();
            endsAt = current.getEndsAt();
        }
        if (endsAt != null && !endsAt.isAfter(startsAt)) {
            throw new InvalidSubscriptionPeriodException();
        }

        // 3. TRIAL FLAG
        boolean trial = change.isFreeTrial() != null
                ? change.isFreeTrial()
                : current != null && current.isTrial();

        // 4. NOTHING CHANGED
        if (current != null && SubscriptionMapper.isRunning(current.getStatus()) && !packageChanged
                && trial == current.isTrial()
                && startsAt.equals(current.getStartsAt())
                && java.util.Objects.equals(endsAt, current.getEndsAt())) {
            return SubscriptionMapper.toEntity(current);
        }
        if (endsAt != null && !endsAt.isAfter(now)) {
            throw new BadRequestException("subscriptionAlreadyEnded");
        }

        // 5. ONE ACTIVE/TRIALING SUBSCRIPTION PER ORGANIZATION+PRODUCT: CLOSE THE OLD ONE FIRST
        if (current != null && SubscriptionMapper.isRunning(current.getStatus())) {
            current.setStatus(SubscriptionMapper.hasEnded(current, now)
                    ? SubscriptionStatus.EXPIRED
                    : SubscriptionStatus.REPLACED);
            subscriptionRepository.saveAndFlush(current);
        }

        SubscriptionDao saved = subscriptionRepository.saveAndFlush(
                newSubscription(organization, packageDao, trial, startsAt, endsAt)
        );
        permissionGranter.grantProductPermissions(organizationId, packageDao.getProduct());
        return SubscriptionMapper.toEntity(saved);
    }

    private PackageDao resolvePackage(UUID packageId, SubscriptionDao current) {
        if (packageId == null) {
            if (current == null) {
                throw new BadRequestException("subscriptionPackageRequired");
            }
            return current.getPackageDao();
        }
        if (current != null && current.getPackageDao().getId().equals(packageId)) {
            return current.getPackageDao();
        }
        return packageRepository.findByIdAndActiveTrueAndAvailableForSaleTrue(packageId)
                .orElseThrow(PackageNotFoundException::new);
    }

    private SubscriptionDao newSubscription(
            OrganizationDao organization,
            PackageDao packageDao,
            boolean trial,
            Instant startsAt,
            Instant endsAt
    ) {
        SubscriptionDao subscription = new SubscriptionDao();
        subscription.setOrganization(organization);
        subscription.setPackageDao(packageDao);
        subscription.setProduct(packageDao.getProduct());
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setBillingPeriod(packageDao.getBillingPeriod());
        subscription.setStartsAt(startsAt);
        subscription.setEndsAt(endsAt);
        subscription.setTrial(trial);
        subscription.setActivatedAt(Instant.now());
        if (trial) {
            subscription.setTrialStartDate(startsAt);
            subscription.setTrialEndDate(endsAt);
            subscription.setAgreedPrice(java.math.BigDecimal.ZERO);
        } else {
            subscription.setAgreedPrice(packageDao.getPrice());
        }
        return subscription;
    }

    @Transactional(readOnly = true)
    public List<Subscription> getHistory(UUID organizationId) {
        if (!organizationRepository.existsById(organizationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found");
        }
        return subscriptionRepository.findAllByOrganization_IdOrderByCreatedAtDesc(organizationId)
                .stream().map(SubscriptionMapper::toEntity).toList();
    }

    public EntitlementSnapshot getEntitlements(UUID organizationId, ProductCode product) {
        OrganizationDao organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
        SubscriptionDao subscription = subscriptionRepository
                .findTopByOrganization_IdAndProductOrderByCreatedAtDesc(organizationId, product)
                .orElse(null);

        if (subscription == null) {
            return EntitlementSnapshot.inactive(organizationId, product, "INACTIVE");
        }

        Instant now = Instant.now();
        String status = subscription.getStatus().name();
        boolean active = organization.isActive()
                && subscription.getStatus() != SubscriptionStatus.CANCELLED
                && subscription.getStatus() != SubscriptionStatus.SUSPENDED;
        if (!organization.isActive()) {
            status = "INACTIVE";
        } else if (active && subscription.getStartsAt().isAfter(now)) {
            status = "NOT_STARTED";
            active = false;
        } else if (active && SubscriptionMapper.hasEnded(subscription, now)) {
            // Renew through PATCH /organizations/{id} with new startsAt/endsAt.
            status = SubscriptionStatus.EXPIRED.name();
            active = false;
        }

        PackageDao packageDao = subscription.getPackageDao();
        var featureData = featureData(packageDao);
        long trialDays = subscription.isTrial() && subscription.getTrialEndDate() != null
                ? Math.max(0, java.time.Duration.between(now, subscription.getTrialEndDate()).toDays() + 1) : 0;
        return new EntitlementSnapshot(
                organizationId,
                packageDao.getId(),
                packageDao.getCode(),
                packageDao.getVersion(),
                product,
                status,
                active,
                subscription.isTrial(),
                active ? trialDays : 0,
                active ? featureData.features() : Map.of(),
                active ? featureData.limits() : Map.of()
        );
    }

    public record EntitlementSnapshot(
            UUID organizationId,
            UUID packageId,
            String packageCode,
            int version,
            ProductCode product,
            String subscriptionStatus,
            boolean active,
            boolean isTrial,
            long trialDaysRemaining,
            Map<String, Object> features,
            Map<String, Integer> limits
    ) {
        private static EntitlementSnapshot inactive(UUID organizationId, ProductCode product, String status) {
            return new EntitlementSnapshot(
                    organizationId, null, null, 0, product, status, false, false, 0,
                    Map.of(), Map.of()
            );
        }
    }

    private Instant periodEnd(Instant start, BillingPeriod period) {
        var utc = start.atZone(ZoneOffset.UTC);
        return (period == BillingPeriod.YEARLY ? utc.plusYears(1) : utc.plusMonths(1)).toInstant();
    }

    /**
     * Features come from the product (every PackageFeatureCode of that product), not from the package.
     * Limits still come from the package row; a missing limit means unlimited.
     */
    private FeatureData featureData(PackageDao packageDao) {
        var features = new LinkedHashMap<String, Object>();
        PackageFeatureCode.codesFor(packageDao.getProduct()).forEach(code -> features.put(code, true));
        var limits = new LinkedHashMap<String, Integer>(packageDao.getLimits());
        return new FeatureData(Map.copyOf(features), Map.copyOf(limits));
    }

    private record FeatureData(Map<String, Object> features, Map<String, Integer> limits) {}
}
