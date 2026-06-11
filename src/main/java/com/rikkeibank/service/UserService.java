package com.rikkeibank.service;

import com.rikkeibank.dto.response.UserResponseDto;
import com.rikkeibank.entity.User;
import com.rikkeibank.exception.ResourceNotFoundException;
import com.rikkeibank.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * UC-02: Get paginated list of all users using JPQL Constructor Projection.
     */
    public Page<UserResponseDto> getAllUsers(int page, int size, String sortBy, String keyword) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(sortBy).descending());

        if (keyword != null && !keyword.isBlank()) {
            return userRepository.searchUsers(keyword, pageable);
        }

        return userRepository.findAllUserDtos(pageable);
    }

    /**
     * UC-02: Get user by ID.
     */
    public UserResponseDto getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        return mapToDto(user);
    }

    /**
     * UC-02: Update user status or information.
     */
    @Transactional
    public UserResponseDto updateUser(Long id, Map<String, Object> updates) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (updates.containsKey("isActive")) {
            user.setIsActive((Boolean) updates.get("isActive"));
        }
        if (updates.containsKey("email")) {
            String newEmail = (String) updates.get("email");
            if (!newEmail.equals(user.getEmail()) && userRepository.existsByEmail(newEmail)) {
                throw new IllegalArgumentException("Email already in use");
            }
            user.setEmail(newEmail);
        }
        if (updates.containsKey("phoneNumber")) {
            user.setPhoneNumber((String) updates.get("phoneNumber"));
        }

        user = userRepository.save(user);
        log.info("[AUDIT] User {} updated by admin/staff", user.getUsername());
        return mapToDto(user);
    }

    /**
     * UC-02: Disable (soft delete) a user.
     */
    @Transactional
    public void deactivateUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        user.setIsActive(false);
        userRepository.save(user);
        log.info("[AUDIT] User {} deactivated", user.getUsername());
    }

    private UserResponseDto mapToDto(User user) {
        return UserResponseDto.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .isActive(user.getIsActive())
                .isKyc(user.getIsKyc())
                .roleName(user.getRole().getName())
                .createdAt(user.getCreatedAt())
                .build();
    }
}