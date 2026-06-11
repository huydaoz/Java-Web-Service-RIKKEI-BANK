package com.rikkeibank.repository;

import com.rikkeibank.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * UC-06: Query transactions where the account participates as EITHER sender OR receiver.
     * Uses OR operator as specified in the requirements.
     */
    @Query("SELECT t FROM Transaction t " +
            "WHERE t.fromAccount.id = :accountId OR t.toAccount.id = :accountId " +
            "ORDER BY t.createdAt DESC")
    Page<Transaction> findAllByAccountId(@Param("accountId") Long accountId, Pageable pageable);

    boolean existsByTransactionCode(String transactionCode);
}