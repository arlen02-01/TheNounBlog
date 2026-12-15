package com.arlen.api_user.blog.dto.response;

import com.arlen.api_user.blog.dto.block.DesignBlockDto;

import java.util.List;
import java.util.Map;

public record DesignDraftResponse(
        Long documentId,
        Long draftVersion,
        Integer schemaVersion,
        Map<String, Object> canvas,
        List<DesignBlockDto> blocks
) {
}
