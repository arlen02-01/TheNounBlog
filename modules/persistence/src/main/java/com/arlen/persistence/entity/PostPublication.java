package com.arlen.persistence.entity;

import jakarta.persistence.*;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.data.domain.Persistable;

@Getter
@Setter
@Entity
@Table(name = "post_publications")
public class PostPublication implements Persistable<Long> {
    @Id
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "current_revision_id", nullable = false)
    private Long currentRevisionId;

    @Column(name = "published_draft_version")
    private Long publishedDraftVersion;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;

    @Transient
    private boolean isNew = true;

    @Override
    public Long getId(){
        return postId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    private void markNotNew() {
        this.isNew = false;
    }
}
