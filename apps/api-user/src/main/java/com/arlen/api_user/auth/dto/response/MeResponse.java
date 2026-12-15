package com.arlen.api_user.auth.dto.response;

public record MeResponse(
        Long id,
        String nickname,
        String email
) {
}
