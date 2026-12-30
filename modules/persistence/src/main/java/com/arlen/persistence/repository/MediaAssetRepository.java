package com.arlen.persistence.repository;

import com.arlen.persistence.entity.MediaAsset;
import com.arlen.persistence.enums.MimeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {
    interface PublicImage {
        Long getMediaAssetId();
        String getObjectKey();
        MimeType getMimeType();
        Long getByteSize();
    }

    @Query("""
            select m.mediaAssetId as mediaAssetId, m.objectKey as objectKey,
                   m.mimeType as mimeType, m.byteSize as byteSize
            from MediaAsset m
            where m.blogId = :blogId and m.deletedAt is null and m.mediaAssetId in :ids
            """)
    List<PublicImage> findPublicImages(@Param("blogId") Long blogId, @Param("ids") Set<Long> ids);

    Long countByBlogIdAndDeletedAtIsNullAndMediaAssetIdIn(Long blogId, Set<Long> mediaAssetIds);
    Optional<MediaAsset> findByMediaAssetIdAndBlogIdAndDeletedAtIsNull(Long assetId, Long blogId);
}
