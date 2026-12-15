package com.arlen.persistence.entity;

import com.arlen.persistence.enums.MimeType;
import jakarta.persistence.*;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Getter
@Setter
@Entity
@Table(name = "media_assets")
public class MediaAsset {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "media_asset_id", nullable = false)
    private Long mediaAssetId;

    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "uploaded_by_user_id", nullable = false)
    private Long uploadedByUserId;

    @Column(name = "object_key", nullable = false, length = 500)
    private String objectKey;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Enumerated(EnumType.STRING)
    @Column(name = "mime_type", nullable = false, length = 120)
    private MimeType mimeType;

    @Column(name = "byte_size", nullable = false)
    private Long byteSize;

    @Column(name = "width_px")
    private Integer widthPx;

    @Column(name = "height_px")
    private Integer heightPx;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;

    @Column(name = "deleted_at", columnDefinition = "timestamp(3) with time zone")
    private Instant deletedAt;
}
