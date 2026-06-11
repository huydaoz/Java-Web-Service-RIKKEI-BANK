package com.rikkeibank.repository;

import com.rikkeibank.dto.response.UserResponseDto;
import com.rikkeibank.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    /**
     * JPQL Constructor Projection: only fetch required columns, not entire entity.
     * Satisfies UC-02 requirement for performance optimization.
     */
    @Query("SELECT new com.rikkeibank.dto.response.UserResponseDto(" +
            "u.id, u.username, u.email, u.phoneNumber, u.isActive, u.isKyc, u.role.name, u.createdAt) " +
            "FROM User u")
    Page<UserResponseDto> findAllUserDtos(Pageable pageable);

    /**
     * Search users by username or email using JPQL Constructor Projection.
     */
    @Query("SELECT new com.rikkeibank.dto.response.UserResponseDto(" +
            "u.id, u.username, u.email, u.phoneNumber, u.isActive, u.isKyc, u.role.name, u.createdAt) " +
            "FROM User u " +
            "WHERE (:keyword IS NULL OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<UserResponseDto> searchUsers(@Param("keyword") String keyword, Pageable pageable);
}