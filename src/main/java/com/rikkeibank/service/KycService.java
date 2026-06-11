package com.rikkeibank.service;

import com.rikkeibank.dto.request.KycApprovalRequest;
import com.rikkeibank.dto.response.KycResponseDto;
import com.rikkeibank.entity.KycProfile;
import com.rikkeibank.entity.User;
import com.rikkeibank.enums.KycStatus;
import com.rikkeibank.exception.ResourceNotFoundException;
import com.rikkeibank.exception.UnauthorizedException;
import com.rikkeibank.repository.KycProfileRepository;
import com.rikkeibank.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class KycService {

    private final KycProfileRepository kycProfileRepository;
    private final UserRepository userRepository;
    private final CloudinaryService cloudinaryService;

    /**
     * UC-05: Customer uploads ID card image for eKYC.
     * Pushes file to Cloudinary, saves URL and sets status = PENDING.
     */
    @Transactional
    public KycResponseDto uploadKyc(
            String idNumber,
            String fullName,
            String dob,
            String sex,
            String address,
            MultipartFile idCardFile,
            String username) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Validate file
        cloudinaryService.validateFile(idCardFile);

        // Check for duplicate KYC submission
        if (kycProfileRepository.existsByUserId(user.getId())) {
            KycProfile existing = kycProfileRepository.findByUserId(user.getId()).get();
            if (existing.getStatus() == KycStatus.PENDING || existing.getStatus() == KycStatus.CONFIRM) {
                throw new IllegalArgumentException("KYC profile already exists with status: " + existing.getStatus());
            }
            // Allow re-upload if REJECTED
            kycProfileRepository.delete(existing);
        }

        // Upload to Cloudinary
        String secureUrl = cloudinaryService.uploadFile(idCardFile, "rikkei-bank/kyc");

        // Parse DOB
        java.time.LocalDate parsedDob = null;
        if (dob != null && !dob.isBlank()) {
            parsedDob = java.time.LocalDate.parse(dob);
        }

        KycProfile kycProfile = KycProfile.builder()
                .idNumber(idNumber)
                .fullName(fullName)
                .dob(parsedDob)
                .sex(sex)
                .address(address)
                .idCardFrontUrl(secureUrl)
                .status(KycStatus.PENDING)
                .user(user)
                .build();

        kycProfile = kycProfileRepository.save(kycProfile);
        log.info("[AUDIT] KYC uploaded for user: {} | Status: PENDING", username);
        return mapToDto(kycProfile);
    }

    /**
     * FR-09: Staff/Admin approves or rejects a KYC profile.
     * State transition: PENDING -> CONFIRM (isKyc=true) or PENDING -> REJECT (isKyc=false).
     */
    @Transactional
    public KycResponseDto approveKyc(Long kycId, KycApprovalRequest request) {
        KycProfile kycProfile = kycProfileRepository.findById(kycId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC profile not found: " + kycId));

        if (kycProfile.getStatus() != KycStatus.PENDING) {
            throw new IllegalArgumentException("KYC profile is not in PENDING state. Current: " + kycProfile.getStatus());
        }

        KycStatus newStatus = request.getStatus();
        if (newStatus != KycStatus.CONFIRM && newStatus != KycStatus.REJECT) {
            throw new IllegalArgumentException("Status must be CONFIRM or REJECT");
        }

        kycProfile.setStatus(newStatus);
        kycProfile.setVerifiedAt(LocalDateTime.now());

        // State transition: update isKyc flag on User
        User user = kycProfile.getUser();
        if (newStatus == KycStatus.CONFIRM) {
            user.setIsKyc(true);
            log.info("[AUDIT] KYC CONFIRMED for user: {}", user.getUsername());
        } else {
            user.setIsKyc(false);
            log.info("[AUDIT] KYC REJECTED for user: {}", user.getUsername());
        }

        userRepository.save(user);
        kycProfile = kycProfileRepository.save(kycProfile);
        return mapToDto(kycProfile);
    }

    /**
     * Get KYC profile for the currently logged-in customer.
     */
    public KycResponseDto getMyKyc(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        KycProfile kycProfile = kycProfileRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No KYC profile found for user: " + username));

        return mapToDto(kycProfile);
    }

    /**
     * Get KYC profile by ID (Staff/Admin view).
     */
    public KycResponseDto getKycById(Long kycId) {
        KycProfile kycProfile = kycProfileRepository.findById(kycId)
                .orElseThrow(() -> new ResourceNotFoundException("KYC profile not found: " + kycId));
        return mapToDto(kycProfile);
    }

    /**
     * Get all PENDING KYC profiles for Staff to review.
     */
    public Page<KycResponseDto> getPendingKycProfiles(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").ascending());
        return kycProfileRepository.findAllByStatus(KycStatus.PENDING, pageable)
                .map(this::mapToDto);
    }

    /**
     * Get all KYC profiles (Admin view).
     */
    public Page<KycResponseDto> getAllKycProfiles(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return kycProfileRepository.findAll(pageable).map(this::mapToDto);
    }

    private KycResponseDto mapToDto(KycProfile kyc) {
        return KycResponseDto.builder()
                .id(kyc.getId())
                .idNumber(kyc.getIdNumber())
                .fullName(kyc.getFullName())
                .dob(kyc.getDob())
                .sex(kyc.getSex())
                .address(kyc.getAddress())
                .idCardFrontUrl(kyc.getIdCardFrontUrl())
                .status(kyc.getStatus())
                .verifiedAt(kyc.getVerifiedAt())
                .createdAt(kyc.getCreatedAt())
                .username(kyc.getUser().getUsername())
                .build();
    }
}