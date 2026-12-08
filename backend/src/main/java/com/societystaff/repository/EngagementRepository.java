package com.societystaff.repository;

import com.societystaff.model.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface EngagementRepository extends JpaRepository<Engagement, Long> {

    List<Engagement> findByResidentOrderByCreatedAtDesc(User resident);

    List<Engagement> findByStaffOrderByCreatedAtDesc(StaffProfile staff);

    List<Engagement> findByResidentAndStatus(User resident, EngagementStatus status);

    List<Engagement> findByStaffAndStatus(StaffProfile staff, EngagementStatus status);

    List<Engagement> findByStaffAndStatusAndResident_Society(StaffProfile staff, EngagementStatus status, Society society);

    boolean existsByResidentAndStaffAndStatusIn(User resident, StaffProfile staff, Collection<EngagementStatus> statuses);
}
