package com.arlen.persistence.entity;

import com.arlen.persistence.enums.DesignBlockActionType;
import com.arlen.persistence.enums.DesignBlockType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "design_blocks")
public class DesignBlock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "design_block_id", nullable = false)
    private Long designBlockId;

    @Column(name = "design_draft_id", nullable = false)
    private Long designDraftId;

    @Column(name = "block_key", nullable = false, length = 64)
    private String blockKey;

    @Column(name = "parent_block_id")
    private Long parentBlockId;

    @Enumerated(EnumType.STRING)
    @Column(name = "block_type", nullable = false, length = 30)
    private DesignBlockType blockType;

    @Column(name = "pos_x", nullable = false, precision = 12, scale = 2)
    private BigDecimal posX = BigDecimal.ZERO;

    @Column(name = "pos_y", nullable = false, precision = 12, scale = 2)
    private BigDecimal posY = BigDecimal.ZERO;

    @Column(name = "width_px", nullable = false, precision = 12, scale = 2)
    private BigDecimal widthPx;

    @Column(name = "height_px", nullable = false, precision = 12, scale = 2)
    private BigDecimal heightPx;

    @Column(name = "z_index", nullable = false)
    private Integer zIndex = 0;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "props_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> propsJson;

    @Column(name = "media_asset_id")
    private Long mediaAssetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", length = 30)
    private DesignBlockActionType actionType;

    @Column(name = "target_document_id")
    private Long targetDocumentId;

    @Column(name = "external_url", length = 2048)
    private String externalUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;
}
