package com.homeinspection.users;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, String>, JpaSpecificationExecutor<UserEntity> {

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByRole(UserRole role);

    boolean existsByEmailIgnoreCase(String email);

    long countByRoleAndActiveTrue(UserRole role);
}
