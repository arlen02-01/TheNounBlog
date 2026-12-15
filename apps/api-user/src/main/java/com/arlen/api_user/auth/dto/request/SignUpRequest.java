package com.arlen.api_user.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @NotBlank
        @Email
        @Size(max=255)
        String email,
        @NotBlank
        String password,
        @NotBlank
        @Size(max=80)
        String nickname
) {}
