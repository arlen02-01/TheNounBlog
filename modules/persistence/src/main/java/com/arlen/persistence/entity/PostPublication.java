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
@Table(name = "post_publications")
public class PostPublication {
    @Id
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "current_revision_id", nullable = false)
    private Long currentRevisionId;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;
}
