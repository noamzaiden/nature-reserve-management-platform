package com.noam.reserve.rangers.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// The sign-in a manager gives a ranger; the password is required only when the account is created
public class RangerAccountRequestDto {

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 255, message = "Email must not exceed 255 characters")
    private String email;

    // BCrypt only reads the first 72 bytes
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    private String password;

    // Getters and Setters
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
