package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.GateLogDto;
import com.societystaff.dto.Dtos.MyStaffToday;
import com.societystaff.dto.Dtos.TodayStatus;
import com.societystaff.model.*;
import com.societystaff.repository.EngagementRepository;
import com.societystaff.repository.GateLogRepository;
import com.societystaff.repository.StaffProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ResidentService {

    private final EngagementRepository engagements;
    private final GateLogRepository gateLogs;
    private final StaffProfileRepository staffProfiles;
    private final DtoMapper mapper;

    /** "Has my cook / maid come today?" for every active arrangement of the resident. */
    @Transactional(readOnly = true)
    public List<MyStaffToday> myStaffToday(User resident) {
        LocalDate today = LocalDate.now();
        Society society = resident.getSociety();
        return engagements.findByResidentAndStatus(resident, EngagementStatus.ACTIVE).stream()
                .filter(e -> !e.getStartDate().isAfter(today) && (e.getEndDate() == null || !e.getEndDate().isBefore(today)))
                .map(e -> {
                    StaffProfile s = e.getStaff();
                    var todayLogs = gateLogs.findByStaffAndSocietyAndEntryTimeBetweenOrderByEntryTimeDesc(
                            s, society, today.atStartOfDay(), today.plusDays(1).atStartOfDay());
                    if (!todayLogs.isEmpty()) {
                        GateLog last = todayLogs.get(0);
                        return new MyStaffToday(mapper.engagement(e),
                                last.getExitTime() == null ? TodayStatus.INSIDE : TodayStatus.LEFT,
                                last.getEntryTime(), last.getExitTime());
                    }
                    TodayStatus status = mapper.leaveOn(s, today).isPresent() ? TodayStatus.ON_LEAVE : TodayStatus.NOT_ARRIVED;
                    return new MyStaffToday(mapper.engagement(e), status, null, null);
                })
                .toList();
    }

    /** Visit history of one of the resident's staff in the resident's society. */
    @Transactional(readOnly = true)
    public List<GateLogDto> attendance(User resident, Long staffId, int days) {
        StaffProfile staff = staffProfiles.findById(staffId).orElseThrow(() -> ApiException.notFound("Staff"));
        if (!engagements.existsByResidentAndStaffAndStatusIn(resident, staff,
                EnumSet.of(EngagementStatus.ACTIVE, EngagementStatus.ENDED))) {
            throw ApiException.forbidden("You can only see attendance of staff who work for you");
        }
        int window = Math.max(1, Math.min(days, 90));
        return gateLogs.findByStaffAndSocietyAndEntryTimeAfterOrderByEntryTimeDesc(
                        staff, resident.getSociety(), LocalDate.now().minusDays(window - 1L).atStartOfDay())
                .stream().map(mapper::gateLog).toList();
    }
}
