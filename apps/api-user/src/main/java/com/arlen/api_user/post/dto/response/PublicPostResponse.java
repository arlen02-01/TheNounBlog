package com.arlen.api_user.post.dto.response;

import java.time.Instant;
import java.util.Map;

public record PublicPostResponse(
        Long blogId,
        Long postId,
        String title,
        String slug,
        Map<String, Object> body,
        Instant publishedAt,
        Long pageViews
) {
    public PublicPostResponse decPageViews(){
        return new PublicPostResponse(blogId, postId, title, slug, body, publishedAt, pageViews-1);
    };
}
