package com.trippact.trippact.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.Locale;

public class JoinForm {
    @NotBlank(message = "Enter an invitation code.")
    @Pattern(regexp = "[A-F0-9]{32}", message = "Enter a valid 32-character invitation code.")
    private String code;

    public static String normalizeCode(String value) {
        return value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
    }

    public String getCode() { return code; }
    public void setCode(String value) { code = normalizeCode(value); }
}
