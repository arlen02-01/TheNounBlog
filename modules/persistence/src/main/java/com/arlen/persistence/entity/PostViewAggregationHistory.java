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
@Table(name = "post_view_aggregation_history")
@IdClass(PostViewAggregationHistory.Key.class)
public class PostViewAggregationHistory {
    @Id
    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Id
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "page_view_count", nullable = false)
    private Long pageViewCount;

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
