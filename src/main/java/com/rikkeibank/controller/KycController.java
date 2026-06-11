package com.rikkeibank.controller;

import com.rikkeibank.dto.request.KycApprovalRequest;
import com.rikkeibank.dto.response.ApiResponse;
import com.rikkeibank.dto.response.KycResponseDto;
import com.rikkeibank.service.KycService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/kyc")
@RequiredArgsConstructor
public class KycController {

    private final KycService kycService;

    /**
     * UC-05 / FR-04: Customer uploads KYC documents (eKYC).
     * POST /api/v1/kyc/upload  (multipart/form-data)
     * Roles: PUBLIC (user must be registered; token optional for re-upload by authenticated users)
     *
     * Form fields: idNumber, fullName, dob (yyyy-MM-dd), sex, address, idCardFile (MultipartFile)
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<KycResponseDto>> uploadKyc(
            @RequestParam("idNumber") String idNumber,
            @RequestParam("fullName") String fullName,
            @RequestParam(value = "dob", required = false) String dob,
            @RequestParam(value = "sex", required = false) String sex,
            @RequestParam(value = "address", required = false) String address,
            @RequestPart("idCardFile") MultipartFile idCardFile,
            @AuthenticationPrincipal UserDetails userDetails) {

        KycResponseDto response = kycService.uploadKyc(
                idNumber, fullName, dob, sex, address, idCardFile, userDetails.getUsername());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("KYC documents uploaded successfully. Status: PENDING", response));
    }

    /**
     * Get current user's own KYC profile.
     * GET /api/v1/kyc/me
     * Roles: CUSTOMER
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<KycResponseDto>> getMyKyc(
            @AuthenticationPrincipal UserDetails userDetails) {

        KycResponseDto response = kycService.getMyKyc(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("KYC profile retrieved", response));
    }

    /**
     * FR-09: Get all PENDING KYC profiles for Staff to review.
     * GET /api/v1/kyc/pending?page=0&size=10
     * Roles: ADMIN, STAFF
     */
    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Page<KycResponseDto>>> getPendingKyc(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<KycResponseDto> pending = kycService.getPendingKycProfiles(page, size);
        return ResponseEntity.ok(ApiResponse.success("Pending KYC profiles retrieved", pending));
    }

    /**
     * Get all KYC profiles (Admin only).
     * GET /api/v1/kyc?page=0&size=10
     * Roles: ADMIN
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<KycResponseDto>>> getAllKyc(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Page<KycResponseDto> all = kycService.getAllKycProfiles(page, size);
        return ResponseEntity.ok(ApiResponse.success("KYC profiles retrieved", all));
    }

    /**
     * Get a single KYC profile by ID (Staff/Admin).
     * GET /api/v1/kyc/{id}
     * Roles: ADMIN, STAFF
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<KycResponseDto>> getKycById(@PathVariable Long id) {
        KycResponseDto response = kycService.getKycById(id);
        return ResponseEntity.ok(ApiResponse.success("KYC profile retrieved", response));
    }

    /**
     * FR-09: Staff/Admin approves or rejects a KYC profile.
     * PUT /api/v1/kyc/{id}/approve
     * Roles: ADMIN, STAFF
     * Body: { "status": "CONFIRM" | "REJECT", "note": "optional" }
     *
     * State transition:
     *   PENDING -> CONFIRM  => user.isKyc = true
     *   PENDING -> REJECT   => user.isKyc = false
     */
    @PutMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<KycResponseDto>> approveKyc(
            @PathVariable Long id,
            @Valid @RequestBody KycApprovalRequest request) {

        KycResponseDto response = kycService.approveKyc(id, request);
        return ResponseEntity.ok(ApiResponse.success(
                "KYC profile " + request.getStatus().name().toLowerCase() + "ed successfully", response));
    }
}