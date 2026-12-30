package com.arlen.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "blog_view_summary")
public class BlogViewSummary {
    @Id
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Column(name = "views_6d", nullable = false)
    private Long views6d = 0L;

    @Column(name = "views_29d", nullable = false)
    private Long views29d = 0L;

    @Column(name = "views_all", nullable = false)
    private Long viewsAll = 0L;
}
