package com.arlen.api_user.blog.dto.response;

import java.util.List;

public record BlogListResponse(
        List<BlogInfo> items,
        int freeSlotLimit,
        int usedSlots,
        int remainingSlots
) {
}
