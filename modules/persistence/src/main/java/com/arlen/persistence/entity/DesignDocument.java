package com.arlen.persistence.entity;

import com.arlen.persistence.enums.DesignDocumentType;
import jakarta.persistence.*;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Getter
@Setter
@Entity
@Table(name = "design_documents")
public class DesignDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "design_document_id", nullable = false)
    private Long designDocumentId;

    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private DesignDocumentType documentType;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "slug", length = 120)
    private String slug;

    @Column(name = "is_home", nullable = false)
    private Boolean isHome = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;

    @Column(name = "deleted_at", columnDefinition = "timestamp(3) with time zone")
    private Instant deletedAt;
}
