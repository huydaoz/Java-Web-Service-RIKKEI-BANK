package com.rikkeibank.service;

import com.rikkeibank.dto.request.TransferRequest;
import com.rikkeibank.dto.response.TransactionResponseDto;
import com.rikkeibank.entity.Account;
import com.rikkeibank.entity.Transaction;
import com.rikkeibank.enums.TransactionType;
import com.rikkeibank.exception.InsufficientBalanceException;
import com.rikkeibank.exception.ResourceNotFoundException;
import com.rikkeibank.exception.UnauthorizedException;
import com.rikkeibank.repository.AccountRepository;
import com.rikkeibank.repository.TransactionRepository;
import com.rikkeibank.util.AccountNumberGenerator;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * UC-04: Transfer money between accounts.
     * - Annotated with @Transactional for ACID guarantee.
     * - Uses Pessimistic Lock to prevent double-spending.
     * - AOP aspect (AuditLoggingAspect) fires @AfterReturning / @AfterThrowing on this method.
     */
    @Transactional
    public TransactionResponseDto transfer(TransferRequest request, String username) {

        if (request.getFromAccountNumber().equals(request.getToAccountNumber())) {
            throw new IllegalArgumentException("Source and destination accounts cannot be the same");
        }

        // Acquire Pessimistic Write Lock on source account (prevent double-spending)
        Account fromAccount = accountRepository.findByAccountNumberWithLock(request.getFromAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Source account not found: " + request.getFromAccountNumber()));

        // Verify ownership
        if (!fromAccount.getUser().getUsername().equals(username)) {
            throw new UnauthorizedException("You do not own the source account");
        }

        // Verify account is active
        if (!fromAccount.getActive()) {
            throw new IllegalArgumentException("Source account is not active");
        }

        // Verify transaction PIN
        if (!passwordEncoder.matches(request.getTransactionPin(), fromAccount.getTransactionPin())) {
            throw new UnauthorizedException("Invalid transaction PIN");
        }

        // Check sufficient balance (UC-04 exception flow)
        if (fromAccount.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance. Available: " + fromAccount.getBalance() +
                            " VND, Required: " + request.getAmount() + " VND");
        }

        // Acquire Pessimistic Write Lock on destination account
        Account toAccount = accountRepository.findByAccountNumberWithLock(request.getToAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Destination account not found: " + request.getToAccountNumber()));

        if (!toAccount.getActive()) {
            throw new IllegalArgumentException("Destination account is not active");
        }

        // Perform the transfer (ACID - all or nothing)
        fromAccount.setBalance(fromAccount.getBalance().subtract(request.getAmount()));
        toAccount.setBalance(toAccount.getBalance().add(request.getAmount()));

        accountRepository.save(fromAccount);
        accountRepository.save(toAccount);

        // Generate unique transaction code
        String txnCode;
        do {
            txnCode = AccountNumberGenerator.generateTransactionCode();
        } while (transactionRepository.existsByTransactionCode(txnCode));

        // Record transaction
        Transaction transaction = Transaction.builder()
                .transactionCode(txnCode)
                .amount(request.getAmount())
                .description(request.getDescription())
                .status("SUCCESS")
                .fromAccount(fromAccount)
                .toAccount(toAccount)
                .build();

        transaction = transactionRepository.save(transaction);

        // AOP @AfterReturning will fire here with the result
        return mapToDto(transaction, fromAccount.getId());
    }

    /**
     * UC-06: Get transaction history for an account.
     * Queries by both from_account_id and to_account_id using OR operator.
     */
    public Page<TransactionResponseDto> getTransactionHistory(Long accountId, String username, int page, int size) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));

        // Verify ownership
        if (!account.getUser().getUsername().equals(username)) {
            throw new UnauthorizedException("You do not own this account");
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<Transaction> transactions = transactionRepository.findAllByAccountId(accountId, pageable);

        return transactions.map(txn -> {
            TransactionResponseDto dto = mapToDto(txn, accountId);
            // UC-06: Determine DEBIT or CREDIT relative to querying account
            if (txn.getFromAccount() != null && txn.getFromAccount().getId().equals(accountId)) {
                dto.setType(TransactionType.DEBIT);
            } else {
                dto.setType(TransactionType.CREDIT);
            }
            return dto;
        });
    }

    private TransactionResponseDto mapToDto(Transaction txn, Long viewerAccountId) {
        TransactionType type = (txn.getFromAccount() != null &&
                txn.getFromAccount().getId().equals(viewerAccountId))
                ? TransactionType.DEBIT : TransactionType.CREDIT;

        return TransactionResponseDto.builder()
                .id(txn.getId())
                .transactionCode(txn.getTransactionCode())
                .amount(txn.getAmount())
                .description(txn.getDescription())
                .status(txn.getStatus())
                .fromAccountNumber(txn.getFromAccount() != null ? txn.getFromAccount().getAccountNumber() : null)
                .toAccountNumber(txn.getToAccount() != null ? txn.getToAccount().getAccountNumber() : null)
                .type(type)
                .createdAt(txn.getCreatedAt())
                .build();
    }
}