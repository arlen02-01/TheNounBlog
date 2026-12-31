package com.arlen.persistence.entity;

import com.arlen.persistence.enums.BlogLifecycleStatus;
import com.arlen.persistence.enums.BlogVisibility;
import jakarta.persistence.*;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Getter
@Setter
@Entity
@Table(name = "blogs")
public class Blog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "design_version", nullable = false)
    private Long designVersion = 1L;

    public void advanceDesignVersion() {
        designVersion++;
    }

    @Column(name = "subdomain", nullable = false, length = 30)
    private String subdomain;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20)
    private BlogVisibility visibility = BlogVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", nullable = false, length = 20)
    private BlogLifecycleStatus lifecycleStatus = BlogLifecycleStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant updatedAt;

    @Column(name = "deleted_at", columnDefinition = "timestamp(3) with time zone")
    private Instant deletedAt;
}
