package com.krikbuzz.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record SignupRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Must be a valid email address")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 100, message = "Password must be between 6 and 100 characters")
            String password,

            @NotBlank(message = "Name is required")
            @Size(max = 120, message = "Name must be at most 120 characters")
            String name
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Must be a valid email address")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {
    }

    public record UserDto(
            String id,
            String email,
            String name,
            Role role
    ) {
        public static UserDto from(UserEntity user) {
            return new UserDto(user.getId(), user.getEmail(), user.getName(), user.getRole());
        }
    }

    public record AuthResponse(
            String token,
            UserDto user
    ) {
    }

    public record MeResponse(
            UserDto user
    ) {
    }
}
