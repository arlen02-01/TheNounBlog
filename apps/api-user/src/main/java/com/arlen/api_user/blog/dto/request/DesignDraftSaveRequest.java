package com.arlen.api_user.blog.dto.request;

import com.arlen.api_user.blog.dto.block.DesignBlockDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;
import java.util.Map;

public record DesignDraftSaveRequest(
        @NotNull
        @Positive
        Long baseVersion,
        @NotNull
        Integer schemaVersion,
        Map<String, Object> canvas,
        @NotNull
        List<@Valid @NotNull DesignBlockDto> blocks
) {
}
