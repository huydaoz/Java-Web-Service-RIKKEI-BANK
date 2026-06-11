package com.rikkeibank.controller;

import com.rikkeibank.dto.response.ApiResponse;
import com.rikkeibank.dto.response.UserResponseDto;
import com.rikkeibank.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * UC-02: Get paginated list of all users.
     * GET /api/v1/users?page=0&size=10&sortBy=createdAt&keyword=
     * Roles: ADMIN, STAFF
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Page<UserResponseDto>>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(required = false) String keyword) {

        Page<UserResponseDto> users = userService.getAllUsers(page, size, sortBy, keyword);
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", users));
    }

    /**
     * UC-02: Get a specific user by ID.
     * GET /api/v1/users/{id}
     * Roles: ADMIN, STAFF
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<UserResponseDto>> getUserById(@PathVariable Long id) {
        UserResponseDto user = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success("User retrieved successfully", user));
    }

    /**
     * UC-02: Partially update user (isActive, email, phoneNumber).
     * PUT /api/v1/users/{id}
     * Roles: ADMIN, STAFF
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<UserResponseDto>> updateUser(
            @PathVariable Long id,
            @RequestBody Map<String, Object> updates) {

        UserResponseDto updated = userService.updateUser(id, updates);
        return ResponseEntity.ok(ApiResponse.success("User updated successfully", updated));
    }

    /**
     * UC-02: Deactivate (soft-delete) a user.
     * DELETE /api/v1/users/{id}
     * Roles: ADMIN only
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deactivateUser(@PathVariable Long id) {
        userService.deactivateUser(id);
        return ResponseEntity.ok(ApiResponse.success("User deactivated successfully"));
    }
}