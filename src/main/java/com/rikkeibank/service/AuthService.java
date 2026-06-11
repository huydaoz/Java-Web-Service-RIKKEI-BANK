package com.rikkeibank.service;

import com.rikkeibank.dto.request.ForgotPasswordRequest;
import com.rikkeibank.dto.request.LoginRequest;
import com.rikkeibank.dto.request.RegisterRequest;
import com.rikkeibank.dto.response.AuthResponse;
import com.rikkeibank.entity.*;
import com.rikkeibank.exception.ResourceNotFoundException;
import com.rikkeibank.exception.UnauthorizedException;
import com.rikkeibank.repository.*;
import com.rikkeibank.security.JwtService;
import com.rikkeibank.util.AccountNumberGenerator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.*;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AccountRepository accountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenBlacklistRepository tokenBlacklistRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final UserDetailsService userDetailsService;
    private final AccountNumberGenerator accountNumberGenerator;

    @Value("${jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    /**
     * UC-01: Authenticate user and issue JWT tokens.
     */
    @Transactional
    public AuthResponse login(String username, String password) {

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password)
            );

            System.out.println("AUTH SUCCESS");

        } catch (Exception e) {

            System.out.println("========== LOGIN ERROR ==========");
            e.printStackTrace();

            User user = userRepository.findByUsername(username).orElse(null);

            if (user != null) {
                System.out.println("Username: " + username);
                System.out.println("DB Password: " + user.getPassword());

                boolean match = passwordEncoder.matches(
                        password,
                        user.getPassword()
                );

                System.out.println("Password Match: " + match);
            } else {
                System.out.println("User not found in database");
            }

            System.out.println("=================================");

            throw e;
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        UserDetails userDetails = userDetailsService.loadUserByUsername(username);

        String accessToken = jwtService.generateAccessToken(userDetails);
        String refreshToken = createRefreshToken(user);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationTime())
                .username(user.getUsername())
                .role(user.getRole().getName())
                .build();
    }

    /**
     * UC-04 (FR-01): Register new customer with account creation.
     */
    @Transactional
    public void register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username already exists");
        }
        if (request.getEmail() != null && userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already exists");
        }

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() -> new ResourceNotFoundException("Role CUSTOMER not found"));

        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .phoneNumber(request.getPhoneNumber())
                .email(request.getEmail())
                .isActive(true)
                .isKyc(false)
                .role(customerRole)
                .build();

        user = userRepository.save(user);

        // Generate unique account number
        String accountNumber;
        do {
            accountNumber = accountNumberGenerator.generate();
        } while (accountRepository.existsByAccountNumber(accountNumber));

        Account account = Account.builder()
                .accountNumber(accountNumber)
                .balance(java.math.BigDecimal.ZERO)
                .currency("VND")
                .transactionPin(passwordEncoder.encode(request.getTransactionPin()))
                .active(true)
                .user(user)
                .build();

        accountRepository.save(account);
        log.info("New customer registered: {} with account: {}", user.getUsername(), accountNumber);
    }

    /**
     * UC-02 (FR-02): Issue new AccessToken using valid RefreshToken.
     */
    @Transactional
    public AuthResponse refreshToken(String refreshTokenValue) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(refreshTokenValue)
                .orElseThrow(() -> new UnauthorizedException("Refresh token not found"));

        if (refreshToken.getRevoked()) {
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        if (refreshToken.getExpiryDate().isBefore(Instant.now())) {
            refreshToken.setRevoked(true);
            refreshTokenRepository.save(refreshToken);
            throw new UnauthorizedException("Refresh token has expired. Please login again");
        }

        User user = refreshToken.getUser();
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUsername());
        String newAccessToken = jwtService.generateAccessToken(userDetails);

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(refreshTokenValue)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationTime())
                .username(user.getUsername())
                .role(user.getRole().getName())
                .build();
    }

    /**
     * UC-03 (FR-03): Logout - add current AccessToken to blacklist.
     */
    @Transactional
    public void logout(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new UnauthorizedException("No token provided");
        }

        String token = authHeader.substring(7);
        String username = jwtService.extractUsername(token);

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Determine expiry time from token
        LocalDateTime expiryAt = jwtService.extractExpiration(token)
                .toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();

        TokenBlacklist blacklisted = TokenBlacklist.builder()
                .accessToken(token)
                .expiryAt(expiryAt)
                .blacklistedAt(LocalDateTime.now())
                .user(user)
                .build();

        tokenBlacklistRepository.save(blacklisted);

        // Also revoke all refresh tokens for this user
        refreshTokenRepository.revokeAllByUserId(user.getId());

        log.info("[AUDIT] User {} logged out and token blacklisted", username);
    }

    /**
     * FR-10: Reset password using username + phone verification.
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!user.getPhoneNumber().equals(request.getPhoneNumber())) {
            throw new UnauthorizedException("Phone number does not match");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        log.info("[AUDIT] Password reset for user: {}", user.getUsername());
    }

    private String createRefreshToken(User user) {
        // Revoke existing refresh tokens
        refreshTokenRepository.revokeAllByUserId(user.getId());

        RefreshToken refreshToken = RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiryDate(Instant.now().plusMillis(refreshTokenExpiration))
                .revoked(false)
                .build();

        return refreshTokenRepository.save(refreshToken).getToken();
    }

}