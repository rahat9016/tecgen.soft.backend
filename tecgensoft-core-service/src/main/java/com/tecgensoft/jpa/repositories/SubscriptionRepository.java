package com.tecgensoft.jpa.repositories;

import com.tecgensoft.jpa.daos.SubscriptionDao;
import com.tecgensoft.service.enums.ProductCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<SubscriptionDao, UUID> {
    Optional<SubscriptionDao> findTopByOrganization_IdAndProductOrderByCreatedAtDesc(
            UUID organizationId,
            ProductCode product
    );

    List<SubscriptionDao> findAllByOrganization_IdOrderByCreatedAtDesc(UUID organizationId);


    Optional<SubscriptionDao> findFirstByOrganization_IdAndProductAndStatusOrderByCreatedAtDesc(
            UUID organizationId,
            ProductCode product,
            com.tecgensoft.service.enums.SubscriptionStatus status
    );
}
