package com.societystaff.repository;

import com.societystaff.model.StaffLeave;
import com.societystaff.model.StaffProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StaffLeaveRepository extends JpaRepository<StaffLeave, Long> {

    List<StaffLeave> findByStaffOrderByFromDateDesc(StaffProfile staff);

    /** The leave covering the given date, if any. Call with the same date twice. */
    Optional<StaffLeave> findFirstByStaffAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByToDateDesc(
            StaffProfile staff, LocalDate date, LocalDate sameDate);
}
