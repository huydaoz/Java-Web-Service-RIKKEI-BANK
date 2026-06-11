package com.rikkeibank.service;

import com.rikkeibank.dto.response.AccountResponseDto;
import com.rikkeibank.entity.Account;
import com.rikkeibank.exception.ResourceNotFoundException;
import com.rikkeibank.exception.UnauthorizedException;
import com.rikkeibank.repository.AccountRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * FR-06: Get account balance by account number.
     * Validates ownership by matching with logged-in username.
     */
    public AccountResponseDto getAccountBalance(String accountNumber, String username) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));

        // Verify ownership
        if (!account.getUser().getUsername().equals(username)) {
            throw new UnauthorizedException("You do not own this account");
        }

        return mapToDto(account);
    }

    /**
     * Get all accounts for a user.
     */
    public List<AccountResponseDto> getAccountsByUsername(String username) {
        return accountRepository.findAll().stream()
                .filter(a -> a.getUser().getUsername().equals(username))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    /**
     * FR-10: Change transaction PIN.
     */
    @Transactional
    public void changeTransactionPin(String accountNumber, String currentPin, String newPin, String username) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));

        if (!account.getUser().getUsername().equals(username)) {
            throw new UnauthorizedException("You do not own this account");
        }

        if (!passwordEncoder.matches(currentPin, account.getTransactionPin())) {
            throw new UnauthorizedException("Current PIN is incorrect");
        }

        account.setTransactionPin(passwordEncoder.encode(newPin));
        accountRepository.save(account);
        log.info("[AUDIT] Transaction PIN changed for account: {}", accountNumber);
    }

    /**
     * Internal method: debit an account (used in transfer).
     * Called with pessimistic lock already applied.
     */
    public void debit(Account account, java.math.BigDecimal amount) {
        account.setBalance(account.getBalance().subtract(amount));
        accountRepository.save(account);
    }

    /**
     * Internal method: credit an account (used in transfer).
     */
    public void credit(Account account, java.math.BigDecimal amount) {
        account.setBalance(account.getBalance().add(amount));
        accountRepository.save(account);
    }

    private AccountResponseDto mapToDto(Account account) {
        return AccountResponseDto.builder()
                .id(account.getId())
                .accountNumber(account.getAccountNumber())
                .balance(account.getBalance())
                .currency(account.getCurrency())
                .active(account.getActive())
                .ownerUsername(account.getUser().getUsername())
                .createdAt(account.getCreatedAt())
                .build();
    }
}