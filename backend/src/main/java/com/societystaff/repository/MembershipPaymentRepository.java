package com.societystaff.repository;

import com.societystaff.model.MembershipPayment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipPaymentRepository extends JpaRepository<MembershipPayment, Long> {
}
