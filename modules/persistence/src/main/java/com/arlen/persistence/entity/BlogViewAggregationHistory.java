package com.arlen.persistence.entity;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "blog_view_aggregation_history")
@IdClass(BlogViewAggregationHistory.Key.class)
public class BlogViewAggregationHistory {
    @Id
    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Id
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "page_view_count", nullable = false)
    private Long pageViewCount;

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
