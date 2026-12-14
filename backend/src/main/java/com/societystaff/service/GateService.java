package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.*;
import com.societystaff.model.*;
import com.societystaff.repository.EngagementRepository;
import com.societystaff.repository.GateLogRepository;
import com.societystaff.repository.StaffProfileRepository;
import com.societystaff.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Digital gate register for security guards. Every entry/exit notifies the residents of this
 * society who employ that staff member, so they know whether their cook/maid has come.
 */
@Service
@RequiredArgsConstructor
public class GateService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a");

    private final GateLogRepository gateLogs;
    private final StaffProfileRepository staffProfiles;
    private final EngagementRepository engagements;
    private final NotificationService notifications;
    private final DtoMapper mapper;
    private final GatePassService gatePasses;
    private final UserRepository users;
    private final LiveEventService live;

    @Transactional(readOnly = true)
    public List<StaffDto> searchStaff(String q) {
        if (q == null || q.trim().length() < 2) {
            return List.of();
        }
        // Guards need the phone number to verify identity at the gate.
        return staffProfiles.searchByNameOrPhone(q.trim()).stream().limit(20).map(p -> mapper.staff(p, true)).toList();
    }

    @Transactional
    public GateLogDto entry(User guard, GateEntryRequest req) {
        Society society = societyOf(guard);
        StaffProfile staff = staffProfiles.findById(req.staffId()).orElseThrow(() -> ApiException.notFound("Staff"));
        if (gateLogs.findFirstByStaffAndSocietyAndExitTimeIsNull(staff, society).isPresent()) {
            throw ApiException.conflict(staff.getUser().getName() + " is already marked inside");
        }
        return mapper.gateLog(recordEntry(guard, society, staff, req.note()));
    }

    @Transactional
    public GateLogDto exit(User guard, Long logId) {
        Society society = societyOf(guard);
        GateLog log = gateLogs.findById(logId).orElseThrow(() -> ApiException.notFound("Gate entry"));
        if (!log.getSociety().getId().equals(society.getId())) {
            throw ApiException.forbidden("This entry belongs to another society");
        }
        if (log.getExitTime() != null) {
            throw ApiException.conflict("Exit already recorded");
        }
        return mapper.gateLog(recordExit(log));
    }

    /** QR / code scan: marks entry if the person is outside, exit if they are inside. */
    @Transactional
    public ScanResult scan(User guard, ScanRequest req) {
        Society society = societyOf(guard);
        StaffProfile staff = staffProfiles.findById(gatePasses.redeem(req.code()))
                .orElseThrow(() -> ApiException.notFound("Staff"));
        var open = gateLogs.findFirstByStaffAndSocietyAndExitTimeIsNull(staff, society);
        GateLog log = open.isPresent() ? recordExit(open.get()) : recordEntry(guard, society, staff, "QR scan");
        String warning = null;
        java.time.LocalTime now = java.time.LocalTime.now();
        if (open.isEmpty() && !WorkHours.allows(staff.getCategory(), now)) {
            // Entry is still recorded (the guard decides), but they are told it's outside working hours.
            warning = "Outside working hours: " + WorkHours.describe(staff.getCategory()) + ".";
        }
        return new ScanResult(open.isPresent() ? ScanAction.EXIT : ScanAction.ENTRY,
                mapper.gateLog(log), mapper.staff(staff, true), warning);
    }

    private GateLog recordEntry(User guard, Society society, StaffProfile staff, String note) {
        GateLog log = new GateLog();
        log.setStaff(staff);
        log.setSociety(society);
        log.setEntryTime(LocalDateTime.now());
        log.setRecordedBy(guard);
        log.setNote(note);
        gateLogs.save(log);

        notifyEmployers(staff, society, "%s (your %s) entered %s at %s."
                .formatted(staff.getUser().getName(), DtoMapper.label(staff.getCategory()), society.getName(),
                        TIME.format(log.getEntryTime())));
        return log;
    }

    private GateLog recordExit(GateLog log) {
        log.setExitTime(LocalDateTime.now());
        StaffProfile staff = log.getStaff();
        Society society = log.getSociety();
        notifyEmployers(staff, society, "%s (your %s) left %s at %s."
                .formatted(staff.getUser().getName(), DtoMapper.label(staff.getCategory()), society.getName(),
                        TIME.format(log.getExitTime())));
        return log;
    }

    @Transactional(readOnly = true)
    public List<GateLogDto> inside(User guard) {
        return gateLogs.findBySocietyAndExitTimeIsNullOrderByEntryTimeDesc(societyOf(guard))
                .stream().map(mapper::gateLog).toList();
    }

    @Transactional(readOnly = true)
    public List<GateLogDto> logs(User guard, LocalDate date) {
        LocalDate day = date == null ? LocalDate.now() : date;
        return gateLogs.findBySocietyAndEntryTimeBetweenOrderByEntryTimeDesc(societyOf(guard),
                        day.atStartOfDay(), day.plusDays(1).atStartOfDay())
                .stream().map(mapper::gateLog).toList();
    }

    /** Tells every guard and admin of the society to refresh their lists (several guards may share a gate). */
    private void broadcastGateChange(Society society) {
        List<Long> ids = java.util.stream.Stream.of(Role.SECURITY, Role.ADMIN)
                .flatMap(r -> users.findBySocietyAndRoleOrderByNameAsc(society, r).stream())
                .map(User::getId).toList();
        live.send(ids, "gate", society.getId());
    }

    private void notifyEmployers(StaffProfile staff, Society society, String message) {
        broadcastGateChange(society);
        engagements.findByStaffAndStatusAndResident_Society(staff, EngagementStatus.ACTIVE, society)
                .forEach(e -> notifications.notify(e.getResident(), message));
    }

    private Society societyOf(User guard) {
        if (guard.getSociety() == null) {
            throw ApiException.badRequest("Your guard account is not linked to a society");
        }
        return guard.getSociety();
    }
}
