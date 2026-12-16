package com.arlen.api_user.blog.dto.response;

import com.arlen.persistence.enums.DesignBlockActionType;
import com.arlen.persistence.enums.DesignBlockType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record BlockActionResponse(
        @NotNull
        DesignBlockActionType type,
        @Positive
        Long targetDocumentId,
        @Size(max = 2048)
        String url
){}
