package com.arlen.api_user.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignInRequest(
        @NotBlank
        @Email
        @Size(max=255)
        String email,
        @NotBlank
        String password
) {}
