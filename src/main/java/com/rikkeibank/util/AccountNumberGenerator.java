package com.rikkeibank.util;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class AccountNumberGenerator {

    private static final String PREFIX = "10";
    private static final int TOTAL_LENGTH = 10;

    /**
     * Generates a unique 10-digit account number starting with "10".
     * Format: 10 + 8 random digits
     */
    public String generate() {
        long randomPart = ThreadLocalRandom.current().nextLong(10_000_000L, 99_999_999L);
        return PREFIX + randomPart;
    }

    /**
     * Generates a unique transaction code.
     * Format: TXN + yyyyMMddHHmmss + 4 random digits
     */
    public static String generateTransactionCode() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "TXN" + timestamp + random;
    }
}