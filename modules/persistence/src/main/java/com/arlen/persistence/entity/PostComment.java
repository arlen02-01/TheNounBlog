package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import com.arlen.persistence.enums.PostCommentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Getter
@Setter
@Entity
@Table(name = "post_comments")
public class PostComment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_comment_id", nullable = false)
    private Long postCommentId;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "author_user_id")
    private Long authorUserId;

    @Column(name = "parent_comment_id")
    private Long parentCommentId;

    @Column(name = "body", nullable = false, columnDefinition = "text")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "comment_status", nullable = false, length = 20)
    private PostCommentStatus commentStatus = PostCommentStatus.VISIBLE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;

    @Column(name = "deleted_at", columnDefinition = "timestamp(3) with time zone")
    private Instant deletedAt;
}
