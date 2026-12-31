package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "post_revisions")
public class PostRevision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_revision_id", nullable = false)
    private Long postRevisionId;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "revision_number", nullable = false)
    private Integer revisionNumber;

    @Column(name = "draft_version")
    private Long draftVersion;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(name = "title_snapshot", nullable = false, length = 250)
    private String titleSnapshot;

    @Column(name = "summary_snapshot", length = 500)
    private String summarySnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "body_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> bodyJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;
}
