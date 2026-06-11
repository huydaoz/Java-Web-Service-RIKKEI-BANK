package com.rikkeibank.aspect;

import com.rikkeibank.dto.request.TransferRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

@Slf4j
@Aspect
@Component
public class AuditLoggingAspect {

    /**
     * Pointcut: intercepts TransactionService.transfer() method.
     */
    @Pointcut("execution(* com.rikkeibank.service.TransactionService.transfer(..))")
    public void transferPointcut() {}

    /**
     * Pointcut: intercepts all balance-changing service methods.
     */
    @Pointcut("execution(* com.rikkeibank.service.AccountService.debit(..)) || " +
            "execution(* com.rikkeibank.service.AccountService.credit(..))")
    public void balanceChangePointcut() {}

    /**
     * UC-04: Log audit trail AFTER successful transfer.
     * @AfterReturning fires only when method completes normally.
     */
    @AfterReturning(pointcut = "transferPointcut()", returning = "result")
    public void logSuccessfulTransfer(JoinPoint joinPoint, Object result) {
        Object[] args = joinPoint.getArgs();
        if (args.length > 0 && args[0] instanceof TransferRequest request) {
            log.info("[AUDIT] Account {} transferred {} VND to Account {} | Description: {} | Status: SUCCESS",
                    request.getFromAccountNumber(),
                    request.getAmount(),
                    request.getToAccountNumber(),
                    request.getDescription() != null ? request.getDescription() : "N/A");
        }
    }

    /**
     * UC-04: Log audit trail AFTER failed transfer.
     * @AfterThrowing fires only when method throws an exception.
     */
    @AfterThrowing(pointcut = "transferPointcut()", throwing = "exception")
    public void logFailedTransfer(JoinPoint joinPoint, Throwable exception) {
        Object[] args = joinPoint.getArgs();
        if (args.length > 0 && args[0] instanceof TransferRequest request) {
            log.error("[AUDIT] FAILED transfer from Account {} to Account {} | Amount: {} | Error: {}",
                    request.getFromAccountNumber(),
                    request.getToAccountNumber(),
                    request.getAmount(),
                    exception.getMessage());
        }
    }

    /**
     * Log any authentication event (login/logout).
     */
    @Pointcut("execution(* com.rikkeibank.service.AuthService.login(..))")
    public void loginPointcut() {}

    @AfterReturning(pointcut = "loginPointcut()", returning = "result")
    public void logSuccessfulLogin(JoinPoint joinPoint, Object result) {
        Object[] args = joinPoint.getArgs();
        if (args.length > 0) {
            log.info("[AUDIT] User login successful | Username: {}", args[0]);
        }
    }

    @AfterThrowing(pointcut = "loginPointcut()", throwing = "exception")
    public void logFailedLogin(JoinPoint joinPoint, Throwable exception) {
        Object[] args = joinPoint.getArgs();
        if (args.length > 0) {
            log.warn("[AUDIT] FAILED login attempt | Username: {} | Error: {}", args[0], exception.getMessage());
        }
    }

    /**
     * Log KYC approval events.
     */
    @Pointcut("execution(* com.rikkeibank.service.KycService.approveKyc(..))")
    public void kycApprovalPointcut() {}

    @AfterReturning(pointcut = "kycApprovalPointcut()", returning = "result")
    public void logKycApproval(JoinPoint joinPoint, Object result) {
        Object[] args = joinPoint.getArgs();
        log.info("[AUDIT] KYC profile {} updated with status: {}", args[0], args[1]);
    }
}