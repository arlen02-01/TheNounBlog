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
@Table(name = "post_tag_links")
@IdClass(PostTagLink.Key.class)
public class PostTagLink {
    @Id
    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Id
    @Column(name = "tag_id", nullable = false)
    private Long tagId;

    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long postId;
        private Long tagId;

        public Key() {
        }

        public Key(Long postId, Long tagId) {
            this.postId = postId;
            this.tagId = tagId;
        }
    }
}
