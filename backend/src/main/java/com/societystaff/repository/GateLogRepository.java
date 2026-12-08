package com.societystaff.repository;

import com.societystaff.model.GateLog;
import com.societystaff.model.Society;
import com.societystaff.model.StaffProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface GateLogRepository extends JpaRepository<GateLog, Long> {

    long countBySocietyAndEntryTimeBetween(Society society, LocalDateTime from, LocalDateTime to);

    long countBySocietyAndExitTimeIsNull(Society society);

    Optional<GateLog> findFirstByStaffAndSocietyAndExitTimeIsNull(StaffProfile staff, Society society);

    List<GateLog> findBySocietyAndExitTimeIsNullOrderByEntryTimeDesc(Society society);

    List<GateLog> findBySocietyAndEntryTimeBetweenOrderByEntryTimeDesc(Society society, LocalDateTime from, LocalDateTime to);

    List<GateLog> findByStaffAndSocietyAndEntryTimeBetweenOrderByEntryTimeDesc(
            StaffProfile staff, Society society, LocalDateTime from, LocalDateTime to);

    List<GateLog> findByStaffAndSocietyAndEntryTimeAfterOrderByEntryTimeDesc(StaffProfile staff, Society society, LocalDateTime after);

    List<GateLog> findByStaffAndEntryTimeAfterOrderByEntryTimeDesc(StaffProfile staff, LocalDateTime after);
}
