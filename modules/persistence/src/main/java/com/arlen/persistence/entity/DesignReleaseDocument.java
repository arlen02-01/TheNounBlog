package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import com.arlen.persistence.enums.DesignDocumentType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "design_release_documents")
public class DesignReleaseDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "design_release_document_id", nullable = false)
    private Long designReleaseDocumentId;

    @Column(name = "design_release_id", nullable = false)
    private Long designReleaseId;

    @Column(name = "design_document_id", nullable = false)
    private Long designDocumentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private DesignDocumentType documentType;

    @Column(name = "route_slug", length = 120)
    private String routeSlug;

    @Column(name = "is_home", nullable = false)
    private Boolean isHome = false;

    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "canvas_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> canvasJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "blocks_json", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> blockJson=List.of();
}
