package com.souqsayarat.auth.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 4, max = 10) String code,
        @NotBlank @Size(min = 8, max = 72) String newPassword
) {
}
