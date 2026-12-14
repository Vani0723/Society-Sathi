package com.societystaff.repository;

import com.societystaff.model.CodePurpose;
import com.societystaff.model.User;
import com.societystaff.model.VerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {

    Optional<VerificationCode> findFirstByUserAndPurposeOrderByCreatedAtDesc(User user, CodePurpose purpose);

    long countByUserAndCreatedAtAfter(User user, LocalDateTime after);

    void deleteByUserAndPurpose(User user, CodePurpose purpose);

    void deleteByUser(User user);
}
