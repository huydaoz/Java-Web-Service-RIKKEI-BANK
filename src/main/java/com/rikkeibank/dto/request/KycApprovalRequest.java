package com.rikkeibank.dto.request;

import com.rikkeibank.enums.KycStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class KycApprovalRequest {

    @NotNull(message = "KYC status is required")
    private KycStatus status;  // CONFIRM or REJECT

    private String note;
}