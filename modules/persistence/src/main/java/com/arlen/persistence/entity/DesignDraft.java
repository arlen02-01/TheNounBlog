package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "design_drafts")
public class DesignDraft {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "design_draft_id", nullable = false)
    private Long designDraftId;

    @Column(name = "design_document_id", nullable = false)
    private Long designDocumentId;

    @Column(name = "draft_version", nullable = false)
    private Long draftVersion = 1L;

    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "canvas_props_json", columnDefinition = "jsonb")
    private Map<String, Object> canvasPropsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "blocks_json", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> blocksJson = List.of();

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;
}
