package com.rikkeibank.dto.response;

import com.rikkeibank.enums.KycStatus;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KycResponseDto {

    private Long id;
    private String idNumber;
    private String fullName;
    private LocalDate dob;
    private String sex;
    private String address;
    private String idCardFrontUrl;
    private KycStatus status;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private String username;
}