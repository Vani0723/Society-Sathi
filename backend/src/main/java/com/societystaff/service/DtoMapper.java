package com.societystaff.service;

import com.societystaff.dto.Dtos.*;
import com.societystaff.model.*;
import com.societystaff.repository.StaffLeaveRepository;
import com.societystaff.repository.StaffProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Optional;

/** Entity to DTO conversion. Must be called inside a transaction (lazy relations). */
@Component
@RequiredArgsConstructor
public class DtoMapper {

    private final StaffLeaveRepository leaves;
    private final StaffProfileRepository staffProfiles;

    public SocietyDto society(Society s) {
        return s == null ? null : new SocietyDto(s.getId(), s.getName(), s.getAddress(), s.getCity());
    }

    public UserDto user(User u) {
        Society s = u.getSociety();
        Long staffId = u.getRole() == Role.STAFF
                ? staffProfiles.findByUser(u).map(StaffProfile::getId).orElse(null) : null;
        return new UserDto(u.getId(), u.getName(), u.getPhone(), u.getRole(),
                s == null ? null : s.getId(), s == null ? null : s.getName(), u.getFlatNumber(), staffId,
                u.getStatus(), u.getCreatedAt(), u.getAlternatePhone(), u.getResidentType());
    }

    public Optional<StaffLeave> leaveOn(StaffProfile p, LocalDate date) {
        return leaves.findFirstByStaffAndFromDateLessThanEqualAndToDateGreaterThanEqualOrderByToDateDesc(p, date, date);
    }

    /**
     * @param includePhone staff phone numbers are only shown to people who already work with them,
     *                     so that browsing the directory does not expose everyone's number.
     */
    public StaffDto staff(StaffProfile p, boolean includePhone) {
        return staff(p, includePhone, LocalDate.now());
    }

    /**
     * Same, with availability evaluated on {@code day} (e.g. the date a resident is searching for),
     * plus a 7-day strip starting that day.
     */
    public StaffDto staff(StaffProfile p, boolean includePhone, LocalDate day) {
        List<StaffLeave> allLeaves = leaves.findByStaffOrderByFromDateDesc(p);
        Optional<StaffLeave> leave = coveringLeave(allLeaves, day);
        List<DayAvailability> week = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = day.plusDays(i);
            week.add(new DayAvailability(d, statusOn(p, allLeaves, d)));
        }
        User u = p.getUser();
        return new StaffDto(p.getId(), u.getId(), u.getName(), includePhone ? u.getPhone() : null,
                p.getCategory(), p.getSkills(), p.getExperienceYears(), p.getExpectedMonthlyRate(),
                p.getHometown(), p.getAbout(), p.isAvailableForWork(),
                leave.isPresent(), leave.map(StaffLeave::getToDate).orElse(null),
                p.getSocieties().stream().sorted(Comparator.comparing(Society::getName)).map(this::society).toList(),
                p.isVerified(), p.getVerifiedBy() == null ? null : p.getVerifiedBy().getName(),
                p.getDailyRate(), p.getPerVisitRate(),
                List.copyOf(p.getWorkingDaySet()), List.copyOf(p.getFreeSlotSet()),
                week.get(0).status(), week);
    }

    /** Leave first (most specific), then weekly off day, then "fully booked". */
    public DayStatus statusOn(StaffProfile p, List<StaffLeave> allLeaves, LocalDate d) {
        if (coveringLeave(allLeaves, d).isPresent()) {
            return DayStatus.ON_LEAVE;
        }
        if (!p.getWorkingDaySet().contains(d.getDayOfWeek())) {
            return DayStatus.OFF_DAY;
        }
        return p.isAvailableForWork() ? DayStatus.AVAILABLE : DayStatus.FULLY_BOOKED;
    }

    public DayStatus statusOn(StaffProfile p, LocalDate d) {
        return statusOn(p, leaves.findByStaffOrderByFromDateDesc(p), d);
    }

    private static Optional<StaffLeave> coveringLeave(List<StaffLeave> all, LocalDate d) {
        return all.stream().filter(l -> !l.getFromDate().isAfter(d) && !l.getToDate().isBefore(d))
                .max(java.util.Comparator.comparing(StaffLeave::getToDate));
    }

    public LeaveDto leave(StaffLeave l) {
        return new LeaveDto(l.getId(), l.getFromDate(), l.getToDate(), l.getReason());
    }

    public EngagementDto engagement(Engagement e) {
        User r = e.getResident();
        // Contact details are exchanged once the request is accepted.
        boolean shareContacts = e.getStatus() == EngagementStatus.ACTIVE || e.getStatus() == EngagementStatus.ENDED;
        return new EngagementDto(e.getId(), e.getType(), e.getStatus(), e.getStartDate(), e.getEndDate(),
                e.getTiming(), e.getNote(), r.getId(), r.getName(), shareContacts ? r.getPhone() : null,
                r.getFlatNumber(), r.getSociety() == null ? null : r.getSociety().getName(),
                staff(e.getStaff(), shareContacts), e.getCreatedAt());
    }

    public GateLogDto gateLog(GateLog g) {
        User u = g.getStaff().getUser();
        return new GateLogDto(g.getId(), g.getStaff().getId(), u.getName(), u.getPhone(), g.getStaff().getCategory(),
                g.getSociety().getName(), g.getEntryTime(), g.getExitTime(), g.getNote(),
                g.getRecordedBy() == null ? null : g.getRecordedBy().getName());
    }

    public ContactDto contact(SocietyContact c) {
        return new ContactDto(c.getId(), c.getName(), c.getTitle(), c.getPhone(), c.getCategory(), c.getHours());
    }

    public EventDto event(SocietyEvent e) {
        return new EventDto(e.getId(), e.getTitle(), e.getDescription(), e.getLocation(), e.getStartTime(), e.getEndTime(),
                e.getCreatedBy() == null ? null : e.getCreatedBy().getName());
    }

    public NoticeDto notice(Notice n) {
        return new NoticeDto(n.getId(), n.getTitle(), n.getBody(), n.getCategory(), n.getAudience(), n.isPinned(),
                n.getCreatedBy() == null ? null : n.getCreatedBy().getName(), n.getCreatedAt());
    }

    public NotificationDto notification(Notification n) {
        return new NotificationDto(n.getId(), n.getMessage(), n.isSeen(), n.getCreatedAt());
    }

    public static String label(StaffCategory c) {
        return switch (c) {
            case COOK -> "cook";
            case MAID -> "maid";
            case ELECTRICIAN -> "electrician";
            case PLUMBER -> "plumber";
            case CARPENTER -> "carpenter";
            case OTHER_REPAIR -> "repair worker";
        };
    }
}
