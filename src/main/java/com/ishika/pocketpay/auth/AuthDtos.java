package com.ishika.pocketpay.auth;

import com.ishika.pocketpay.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Auth ke request/response objects ek hi file me (chhote records hai). */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be exactly 10 digits") String phone,
            @NotBlank @Size(min = 8, max = 64) String password,
            @NotNull Role role,
            // TEEN register kare to parent ka phone dena zaroori hai
            @Pattern(regexp = "\\d{10}", message = "must be exactly 10 digits") String parentPhone) {
    }

    public record LoginRequest(@NotBlank String phone, @NotBlank String password) {
    }

    public record AuthResponse(Long userId, String name, Role role, String accessToken, long expiresInSeconds) {
    }
}
