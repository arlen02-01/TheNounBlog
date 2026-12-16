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
@Table(name = "post_daily_stats")
@IdClass(PostDailyStat.Key.class)
public class PostDailyStat {
    @Id
    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Id
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "page_view_count", nullable = false)
    private Long pageViewCount = 0L;

    @Column(name = "unique_visitor_count", nullable = false)
    private Long uniqueVisitorCount = 0L;

    @EqualsAndHashCode
    public static class Key implements Serializable {
        private LocalDate statDate;
        private Long postId;

        public Key() {
        }

        public Key(LocalDate statDate, Long postId) {
            this.statDate = statDate;
            this.postId = postId;
        }
    }
}
