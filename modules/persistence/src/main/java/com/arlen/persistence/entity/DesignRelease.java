package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Getter
@Setter
@Entity
@Table(name = "design_releases")
public class DesignRelease {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "design_release_id", nullable = false)
    private Long designReleaseId;

    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "release_number", nullable = false)
    private Integer releaseNumber;

    @CreationTimestamp
    @Column(name = "published_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant publishedAt;

    @Column(name = "release_note", length = 300)
    private String releaseNote;
}
