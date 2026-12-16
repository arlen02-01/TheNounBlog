package com.arlen.api_user.blog.dto.response;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record BlockLayoutResponse(
        @NotNull
        BigDecimal x,
        @NotNull
        BigDecimal y,
        @NotNull
        @Positive
        BigDecimal width,
        @NotNull
        @Positive
        BigDecimal height,
        Integer zIndex,
        Integer sortOrder
){}
