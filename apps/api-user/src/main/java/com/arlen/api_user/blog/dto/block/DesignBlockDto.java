package com.arlen.api_user.blog.dto.block;

import com.arlen.api_user.blog.dto.response.BlockActionResponse;
import com.arlen.api_user.blog.dto.response.BlockLayoutResponse;
import com.arlen.persistence.enums.DesignBlockType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record DesignBlockDto(
        @NotBlank
        @Size(max=64)
        String key,
        String parentKey,
        @NotNull
        DesignBlockType type,
        @NotNull
        @Valid
        BlockLayoutResponse layout,
        @NotNull
        Map<String, Object> props,
        @Positive
        Long mediaAssetId,
        @Valid
        BlockActionResponse action
) {}
