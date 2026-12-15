package com.arlen.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "blog_topic_links")
@IdClass(BlogTopicLink.Key.class)
public class BlogTopicLink {
    @Id
    @Column(name = "blog_id", nullable = false)
    private Long blogId;

    @Id
    @Column(name = "topic_id", nullable = false)
    private Long topicId;

    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long blogId;
        private Long topicId;

        public Key() {
        }

        public Key(Long blogId, Long topicId) {
            this.blogId = blogId;
            this.topicId = topicId;
        }
    }
}
