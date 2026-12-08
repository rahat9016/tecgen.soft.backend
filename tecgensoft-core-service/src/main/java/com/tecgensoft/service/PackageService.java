package com.tecgensoft.service;

import com.tecgensoft.common.component.StorageFileSupport;
import com.tecgensoft.common.exceptions.BadRequestException;
import com.tecgensoft.common.exceptions.StorageException;
import com.tecgensoft.common.service.FileStorageService;
import com.tecgensoft.http.dtos.requests.UpdatePackageRequest;
import com.tecgensoft.http.validations.ValidationUtil;
import com.tecgensoft.jpa.daos.PackageDao;
import com.tecgensoft.jpa.repositories.PackageRepository;
import com.tecgensoft.mapper.PackageMapper;
import com.tecgensoft.service.entities.SubscriptionPlan;
import com.tecgensoft.service.enums.ProductCode;
import com.tecgensoft.service.exceptions.PackageNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class PackageService {

    public static final int MAX_IMAGES = 10;

    private final PackageRepository packageRepository;
    private final FileStorageService fileStorageService;

    public SubscriptionPlan create(SubscriptionPlan plan, List<MultipartFile> images) {
        List<MultipartFile> newImages = nonEmpty(images);
        requireWithinImageLimit(newImages.size());

        List<String> uploaded = upload(newImages);

        int version = packageRepository.findLatestVersion(plan.code()) + 1;
        PackageDao saved = packageRepository.saveAndFlush(
                PackageMapper.toDao(plan.withImages(uploaded), version));
        return PackageMapper.toEntity(saved);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlan> getAll(ProductCode product) {
        List<PackageDao> packages = product == null
                ? packageRepository.findAllByOrderByProductAscCodeAscVersionDesc()
                : packageRepository.findAllByProductOrderByCodeAscVersionDesc(product);
        return packages.stream().map(PackageMapper::toEntity).toList();
    }


    @Transactional(readOnly=true)
    public SubscriptionPlan get(UUID packageId) {
        return packageRepository.findById(packageId).map(PackageMapper::toEntity)
                .orElseThrow(PackageNotFoundException::new);
    }

    public SubscriptionPlan update(UUID packageId, UpdatePackageRequest request) {
        PackageDao dao=packageRepository.findById(packageId)
                .orElseThrow(PackageNotFoundException::new);
        dao.setDisplayName(request.getDisplayName().trim());
        dao.setDescription(request.getDescription());
        if(request.getBillingPeriod()!=null) dao.setBillingPeriod(request.getBillingPeriod());
        dao.setCurrency(request.getCurrency().toUpperCase(Locale.ROOT));
        dao.setPrice(request.getPrice().setScale(2,RoundingMode.UNNECESSARY));
        if(request.getActive()!=null) dao.setActive(request.getActive());
        if(request.getAvailableForSale()!=null) dao.setAvailableForSale(request.getAvailableForSale());

        // IMAGES: REMOVE REQUESTED KEYS, THEN APPEND NEW UPLOADS
        List<String> current = new ArrayList<>(dao.getImages() == null ? List.of() : dao.getImages());
        Set<String> toRemove = new LinkedHashSet<>(request.getRemoveImages() == null ? List.of()
                : request.getRemoveImages().stream().filter(Objects::nonNull).map(String::trim)
                        .filter(key -> !key.isEmpty()).toList());
        for (String key : toRemove) {
            if (!current.contains(key)) {
                throw new BadRequestException("packageImageNotFound", key);
            }
        }
        current.removeAll(toRemove);

        List<MultipartFile> newImages = nonEmpty(request.getImages());
        requireWithinImageLimit(current.size() + newImages.size());
        current.addAll(upload(newImages));

        dao.setImages(current);
        PackageDao saved = packageRepository.saveAndFlush(dao);

        // STORAGE DELETE ONLY AFTER THE DB CHANGE IS COMMITTED
        deleteAfterCommit(toRemove);
        return PackageMapper.toEntity(saved);
    }

    /** Viewable URL for an image key; null when storage cannot produce one. */
    public String imageUrl(String key) {
        try {
            return fileStorageService.getPublicUrl(key);
        } catch (StorageException ex) {
            log.warn("Package image has no public URL: {}", ex.getMessage());
            return null;
        }
    }

    private List<MultipartFile> nonEmpty(List<MultipartFile> images) {
        return images == null ? List.of()
                : images.stream().filter(file -> file != null && !file.isEmpty()).toList();
    }

    private void requireWithinImageLimit(int count) {
        if (count > MAX_IMAGES) {
            throw new BadRequestException("packageImageLimit", MAX_IMAGES);
        }
    }

    /** Validates every file first, then uploads; uploaded files are deleted if the transaction rolls back. */
    private List<String> upload(List<MultipartFile> images) {
        images.forEach(ValidationUtil::validateMediaType);
        List<String> keys = new ArrayList<>();
        for (MultipartFile image : images) {
            String key = fileStorageService.uploadPublicFile(image, StorageFileSupport.PACKAGE_IMAGES);
            keys.add(key);
            deleteOnRollback(key);
        }
        return keys;
    }

    private void deleteOnRollback(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteQuietly(key);
                }
            }
        });
    }

    private void deleteAfterCommit(Set<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                keys.forEach(PackageService.this::deleteQuietly);
            }
        });
    }

    private void deleteQuietly(String key) {
        try {
            fileStorageService.deleteFile(key);
        } catch (Exception exception) {
            log.error("Failed to delete package image: {}", key, exception);
        }
    }
}
