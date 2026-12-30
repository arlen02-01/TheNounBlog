package com.arlen.api_user.post.dto.response;

import com.arlen.persistence.enums.PostStatus;

public record PostWriteResponse(
        Long postId,
        Long draftVersion,
        PostStatus postStatus
) {
}
