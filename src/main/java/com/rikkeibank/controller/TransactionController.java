package com.rikkeibank.controller;

import com.rikkeibank.dto.request.TransferRequest;
import com.rikkeibank.dto.response.ApiResponse;
import com.rikkeibank.dto.response.TransactionResponseDto;
import com.rikkeibank.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    /**
     * UC-04 / FR-07: Transfer money (internal / inter-bank).
     * POST /api/v1/transactions/transfer
     * Roles: CUSTOMER
     * AOP @AfterReturning / @AfterThrowing fires on TransactionService.transfer()
     */
    @PostMapping("/transfer")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<TransactionResponseDto>> transfer(
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        TransactionResponseDto result = transactionService.transfer(request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Transfer completed successfully", result));
    }

    /**
     * UC-06 / FR-08: Get transaction history for an account.
     * GET /api/v1/transactions/history/{accountId}?page=0&size=10
     * Roles: CUSTOMER (owner only)
     * Returns DEBIT/CREDIT type relative to the querying account.
     */
    @GetMapping("/history/{accountId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<Page<TransactionResponseDto>>> getTransactionHistory(
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails userDetails) {

        Page<TransactionResponseDto> history = transactionService.getTransactionHistory(
                accountId, userDetails.getUsername(), page, size);
        return ResponseEntity.ok(ApiResponse.success("Transaction history retrieved successfully", history));
    }
}