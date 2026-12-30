package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import com.arlen.persistence.enums.PostStatus;
import com.arlen.persistence.enums.PostVisibility;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "posts")
public class Post {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "author_user_id", nullable = false)
    private Long authorUserId;

    @Column(name = "post_category_id")
    private Long postCategoryId;

    @Column(name = "slug", nullable = false, length = 180)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "post_status", nullable = false, length = 20)
    private PostStatus postStatus = PostStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20)
    private PostVisibility visibility = PostVisibility.PUBLIC;

    @Column(name = "draft_version", nullable = false)
    private Long draftVersion = 1L;

    @Column(name = "title", nullable = false, length = 250)
    private String title;

    @Column(name = "summary", length = 500)
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "draft_body_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> draftBodyJson;

    @Column(name = "scheduled_at", columnDefinition = "timestamp(3) with time zone")
    private Instant scheduledAt;

    @Column(name = "published_at", columnDefinition = "timestamp(3) with time zone")
    private Instant publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;

    @Column(name = "deleted_at", columnDefinition = "timestamp(3) with time zone")
    private Instant deletedAt;
}
