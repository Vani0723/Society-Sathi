package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.*;
import com.societystaff.model.*;
import com.societystaff.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StaffService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM");

    private final StaffProfileRepository staffProfiles;
    private final StaffLeaveRepository leaves;
    private final EngagementRepository engagements;
    private final SocietyRepository societies;
    private final GateLogRepository gateLogs;
    private final NotificationService notifications;
    private final DtoMapper mapper;
    private final GatePassService gatePasses;

    /**
     * Directory search for residents. Staff free on the given date come first,
     * then those who work in the resident's own society.
     */
    @Transactional(readOnly = true)
    public List<StaffDto> search(User viewer, StaffCategory category, LocalDate date, boolean onlyAvailable) {
        LocalDate day = date == null ? LocalDate.now() : date;
        List<StaffProfile> found = category == null ? staffProfiles.findAll() : staffProfiles.findByCategory(category);
        Long mySociety = viewer.getSociety() == null ? null : viewer.getSociety().getId();

        record Row(StaffProfile p, boolean free, boolean local) {
        }
        return found.stream()
                .map(p -> new Row(p, mapper.statusOn(p, day) == DayStatus.AVAILABLE,
                        mySociety != null && p.getSocieties().stream().anyMatch(s -> s.getId().equals(mySociety))))
                .filter(r -> !onlyAvailable || r.free())
                .sorted(Comparator.comparing((Row r) -> !r.free()).thenComparing(r -> !r.local())
                        .thenComparing(r -> r.p().getUser().getName()))
                .map(r -> mapper.staff(r.p(), false, day))
                .toList();
    }

    @Transactional(readOnly = true)
    public StaffDto get(Long id) {
        return mapper.staff(staffProfiles.findById(id).orElseThrow(() -> ApiException.notFound("Staff")), false);
    }

    /** Exact phone match only, so the directory can't be scraped for numbers. */
    @Transactional(readOnly = true)
    public StaffDto lookupByPhone(String phone) {
        return staffProfiles.findByUser_Phone(phone == null ? "" : phone.trim())
                .map(p -> mapper.staff(p, false))
                .orElseThrow(() -> new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,
                        "No cook, maid or worker with this number is on SocietySathi yet. Ask them to sign up."));
    }

    @Transactional(readOnly = true)
    public StaffDto myProfile(User u) {
        return mapper.staff(profileOf(u), true);
    }

    @Transactional
    public StaffDto updateProfile(User u, StaffProfileUpdate req) {
        StaffProfile p = profileOf(u);
        p.setCategory(req.category());
        p.setSkills(req.skills());
        p.setExperienceYears(req.experienceYears());
        p.setExpectedMonthlyRate(req.expectedMonthlyRate());
        p.setHometown(req.hometown());
        p.setAbout(req.about());
        p.setAvailableForWork(req.availableForWork());
        p.setDailyRate(req.dailyRate());
        p.setPerVisitRate(req.perVisitRate());
        if (req.maxFlats() != null) {
            p.setMaxFlats(req.maxFlats());
        }
        if (req.maxJobsPerDay() != null) {
            p.setMaxJobsPerDay(req.maxJobsPerDay());
        }
        if (req.workingDays() != null) {
            p.setWorkingDaySet(req.workingDays());
        }
        if (req.freeSlots() != null) {
            p.setFreeSlotSet(req.freeSlots());
        }
        if (req.societyIds() != null) {
            p.getSocieties().clear();
            p.getSocieties().addAll(societies.findAllById(req.societyIds()));
        }
        return mapper.staff(p, true);
    }

    @Transactional(readOnly = true)
    public List<LeaveDto> myLeaves(User u) {
        return leaves.findByStaffOrderByFromDateDesc(profileOf(u)).stream().map(mapper::leave).toList();
    }

    /** Marks a leave and tells every resident the staff member currently works for, so they can arrange a replacement early. */
    @Transactional
    public LeaveDto addLeave(User u, LeaveRequest req) {
        if (req.toDate().isBefore(req.fromDate())) {
            throw ApiException.badRequest("End date cannot be before start date");
        }
        if (req.toDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Leave cannot be entirely in the past");
        }
        StaffProfile p = profileOf(u);
        StaffLeave l = new StaffLeave();
        l.setStaff(p);
        l.setFromDate(req.fromDate());
        l.setToDate(req.toDate());
        l.setReason(req.reason());
        leaves.save(l);

        String msg = "%s (your %s) will be on leave from %s to %s. You can book a temporary %s in the app."
                .formatted(u.getName(), DtoMapper.label(p.getCategory()), DAY.format(req.fromDate()),
                        DAY.format(req.toDate()), DtoMapper.label(p.getCategory()));
        engagements.findByStaffAndStatus(p, EngagementStatus.ACTIVE)
                .forEach(e -> notifications.notify(e.getResident(), msg));
        return mapper.leave(l);
    }

    @Transactional
    public void deleteLeave(User u, Long leaveId) {
        StaffProfile p = profileOf(u);
        StaffLeave l = leaves.findById(leaveId).orElseThrow(() -> ApiException.notFound("Leave"));
        if (!l.getStaff().getId().equals(p.getId())) {
            throw ApiException.forbidden("Not your leave");
        }
        leaves.delete(l);
        String msg = "%s cancelled their leave (%s to %s) and will come as usual."
                .formatted(u.getName(), DAY.format(l.getFromDate()), DAY.format(l.getToDate()));
        engagements.findByStaffAndStatus(p, EngagementStatus.ACTIVE)
                .forEach(e -> notifications.notify(e.getResident(), msg));
    }

    /** The staff member's own visit history across all societies, last 30 days. */
    @Transactional(readOnly = true)
    public List<GateLogDto> myAttendance(User u) {
        return gateLogs.findByStaffAndEntryTimeAfterOrderByEntryTimeDesc(profileOf(u), LocalDateTime.now().minusDays(30))
                .stream().map(mapper::gateLog).toList();
    }

    public GatePassDto gatePass(User u) {
        return gatePasses.issue(profileOf(u).getId());
    }

    StaffProfile profileOf(User u) {
        return staffProfiles.findByUser(u).orElseThrow(() -> ApiException.notFound("Staff profile"));
    }
}
