package com.khmerrex.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByPhoneNumber(String phoneNumber);
    Optional<User> findByUsernameOrPhoneNumber(String username, String phoneNumber);
    boolean existsByUsername(String username);
    boolean existsByPhoneNumber(String phoneNumber);
}