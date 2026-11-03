package com.trippact.trippact.account;

import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

public class RegisterForm {
    @NotBlank(message = "Enter your display name.")
    @Size(max = 80, message = "Display names can have at most 80 characters.")
    private String displayName;

    @NotBlank(message = "Enter your email address.")
    @Email(message = "Enter a valid email address.")
    @Size(max = 254, message = "Email addresses can have at most 254 characters.")
    private String email;

    @NotBlank(message = "Enter a password.")
    @Size(min = 8, max = 72, message = "Use a password with 8 to 72 characters.")
    private String password;

    @NotBlank(message = "Confirm your password.")
    private String passwordConfirmation;

    @AssertTrue(message = "The passwords must match.")
    public boolean isPasswordsMatching() {
        return Objects.equals(password, passwordConfirmation);
    }

    @AssertTrue(message = "Your password must fit within 72 UTF-8 bytes.")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static String normalizeEmail(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String value) { displayName = value == null ? null : value.strip(); }
    public String getEmail() { return email; }
    public void setEmail(String value) { email = normalizeEmail(value); }
    public String getPassword() { return password; }
    public void setPassword(String value) { password = value; }
    public String getPasswordConfirmation() { return passwordConfirmation; }
    public void setPasswordConfirmation(String value) { passwordConfirmation = value; }
}
