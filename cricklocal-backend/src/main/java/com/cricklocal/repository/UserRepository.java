package com.cricklocal.repository;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.entity.UserAccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    List<User> findAllByRoleAndActiveTrueAndAccountStatus(
            UserRole role,
            UserAccountStatus accountStatus
    );

    Optional<User> findByPhoneNumber(String phoneNumber);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);
}