package com.arlen.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "post_view_summary")
public class PostViewSummary {
    @Id
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "views_6d", nullable = false)
    private Long views6d = 0L;

    @Column(name = "views_29d", nullable = false)
    private Long views29d = 0L;

    @Column(name = "views_all", nullable = false)
    private Long viewsAll = 0L;
}

