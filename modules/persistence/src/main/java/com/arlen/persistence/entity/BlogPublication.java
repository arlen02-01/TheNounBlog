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
@Table(name = "blog_publications")
public class BlogPublication implements Persistable<Long> {
    @Id
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "current_release_id", nullable = false)
    private Long currentReleaseId;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;

    @Transient
    private boolean isNew = true;

    @Override
    public Long getId(){
        return blogId;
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
