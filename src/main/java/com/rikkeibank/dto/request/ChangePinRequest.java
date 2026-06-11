package com.rikkeibank.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangePinRequest {

    @NotBlank(message = "Account number is required")
    private String accountNumber;

    @NotBlank(message = "Current PIN is required")
    @Pattern(regexp = "^[0-9]{6}$", message = "Current PIN must be exactly 6 digits")
    private String currentPin;

    @NotBlank(message = "New PIN is required")
    @Pattern(regexp = "^[0-9]{6}$", message = "New PIN must be exactly 6 digits")
    private String newPin;
}