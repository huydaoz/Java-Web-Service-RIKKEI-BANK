package com.rikkeibank.controller;

import com.rikkeibank.dto.request.ChangePinRequest;
import com.rikkeibank.dto.response.AccountResponseDto;
import com.rikkeibank.dto.response.ApiResponse;
import com.rikkeibank.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    /**
     * FR-06: Check account balance.
     * GET /api/v1/accounts/{accountNumber}/balance
     * Roles: CUSTOMER (owner only)
     */
    @GetMapping("/{accountNumber}/balance")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<AccountResponseDto>> getBalance(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal UserDetails userDetails) {

        AccountResponseDto dto = accountService.getAccountBalance(accountNumber, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Balance retrieved successfully", dto));
    }

    /**
     * Get all accounts belonging to the current user.
     * GET /api/v1/accounts/my
     * Roles: CUSTOMER
     */
    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<AccountResponseDto>>> getMyAccounts(
            @AuthenticationPrincipal UserDetails userDetails) {

        List<AccountResponseDto> accounts = accountService.getAccountsByUsername(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Accounts retrieved successfully", accounts));
    }

    /**
     * FR-10: Change transaction PIN.
     * PUT /api/v1/accounts/pin
     * Roles: CUSTOMER (owner only)
     */
    @PutMapping("/pin")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<Void>> changePin(
            @Valid @RequestBody ChangePinRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        accountService.changeTransactionPin(
                request.getAccountNumber(),
                request.getCurrentPin(),
                request.getNewPin(),
                userDetails.getUsername()
        );
        return ResponseEntity.ok(ApiResponse.success("Transaction PIN changed successfully"));
    }
}