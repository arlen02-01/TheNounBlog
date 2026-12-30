package com.arlen.api_user.post;

import com.arlen.persistence.enums.PostStatus;

enum PostStatusFilter {
    ALL(null),
    DRAFT(PostStatus.DRAFT),
    PUBLISHED(PostStatus.PUBLISHED);

    private final PostStatus postStatus;

    PostStatusFilter(PostStatus postStatus) {
        this.postStatus = postStatus;
    }

    PostStatus postStatus() {
        return postStatus;
    }
}
