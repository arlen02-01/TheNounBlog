package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

@Getter
@Setter
@Entity
@Table(name = "blog_settings")
public class BlogSettings {
    @Id
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "allow_comments", nullable = false)
    private Boolean allowComments = true;

    @Column(name = "allow_search_indexing", nullable = false)
    private Boolean allowSearchIndexing = true;

    @Column(name = "seo_title", length = 180)
    private String seoTitle;

    @Column(name = "seo_description", length = 300)
    private String seoDescription;

    @Column(name = "timezone", nullable = false, length = 40)
    private String timezone = "Asia/Seoul";

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;
}
