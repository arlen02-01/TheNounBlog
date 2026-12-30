package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import com.arlen.persistence.enums.VisitReferrerType;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "visit_events")
public class VisitEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "visit_event_id", nullable = false)
    private Long visitEventId;

    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "post_id")
    private Long postId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "visitor_key", length = 64, columnDefinition = "char(64)")
    private String visitorKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "referrer_type", nullable = false, length = 20)
    private VisitReferrerType referrerType = VisitReferrerType.DIRECT;

    @Column(name = "referrer_domain", length = 255)
    private String referrerDomain;

    @Column(name = "occurred_at", nullable = false, columnDefinition = "timestamp(3) with time zone")
    private Instant occurredAt = Instant.now();
}
