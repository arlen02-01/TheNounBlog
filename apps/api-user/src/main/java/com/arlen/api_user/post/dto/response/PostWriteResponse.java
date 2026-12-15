package com.arlen.api_user.post.dto.response;

public record PostWriteResponse(
        Long postId,
        Long draftVersion,
        String postStatus
) {
}
