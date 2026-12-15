package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "blog_daily_stats")
@IdClass(BlogDailyStat.Key.class)
public class BlogDailyStat {
    @Id
    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Id
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "page_view_count", nullable = false)
    private Long pageViewCount = 0L;

    @Column(name = "visit_count", nullable = false)
    private Long visitCount = 0L;

    @Column(name = "unique_visitor_count", nullable = false)
    private Long uniqueVisitorCount = 0L;

    @Column(name = "search_referral_count", nullable = false)
    private Long searchReferralCount = 0L;

    @Column(name = "external_referral_count", nullable = false)
    private Long externalReferralCount = 0L;

    @Column(name = "direct_referral_count", nullable = false)
    private Long directReferralCount = 0L;

    @EqualsAndHashCode
    public static class Key implements Serializable {
        private LocalDate statDate;
        private Long blogId;

        public Key() {
        }

        public Key(LocalDate statDate, Long blogId) {
            this.statDate = statDate;
            this.blogId = blogId;
        }
    }
}
