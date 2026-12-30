package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import com.arlen.persistence.enums.BlogSlotEntitlementStatus;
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

@Getter
@Setter
@Entity
@Table(name = "blog_slot_entitlements")
public class BlogSlotEntitlement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "entitlement_id", nullable = false)
    private Long entitlementId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "slot_order_id")
    private Long slotOrderId;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "grant_type", nullable = false, length = 20)
    private String grantType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BlogSlotEntitlementStatus status = BlogSlotEntitlementStatus.ACTIVE;

    @Column(name = "valid_from", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant validFrom = Instant.now();

    @Column(name = "valid_until", columnDefinition = "timestamp(3) with time zone")
    private Instant validUntil;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant createdAt;
}
