package com.societystaff.repository;

import com.societystaff.model.Society;
import com.societystaff.model.SocietyEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface SocietyEventRepository extends JpaRepository<SocietyEvent, Long> {

    /** Events not yet over (still running, or starting later). */
    @Query("""
            select e from SocietyEvent e where e.society = :society
            and (e.endTime >= :now or (e.endTime is null and e.startTime >= :startOfToday))
            order by e.startTime""")
    List<SocietyEvent> findUpcoming(@Param("society") Society society, @Param("now") LocalDateTime now,
                                    @Param("startOfToday") LocalDateTime startOfToday);
}
