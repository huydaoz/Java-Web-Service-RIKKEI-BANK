package com.rikkeibank.dto.response;

import com.rikkeibank.enums.TransactionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionResponseDto {

    private Long id;
    private String transactionCode;
    private BigDecimal amount;
    private String description;
    private String status;
    private String fromAccountNumber;
    private String toAccountNumber;
    private TransactionType type;   // DEBIT or CREDIT relative to querying account
    private LocalDateTime createdAt;
}