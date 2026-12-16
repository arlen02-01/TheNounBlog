package com.arlen.persistence.repository;

import com.arlen.persistence.entity.MediaAsset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {
    Long countByBlogIdAndDeletedAtIsNullAndMediaAssetIdIn(Long blogId, Set<Long> mediaAssetIds);
    Optional<MediaAsset> findByMediaAssetIdAndBlogIdAndDeletedAtIsNull(Long assetId, Long blogId);
}
