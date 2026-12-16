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
    private final com.societystaff.repository.EngagementRepository engagements;

    public SocietyDto society(Society s) {
        return s == null ? null : new SocietyDto(s.getId(), s.getName(), s.getAddress(), s.getCity());
    }

    public UserDto user(User u) {
        Society s = u.getSociety();
        Long staffId = u.getRole() == Role.STAFF
                ? staffProfiles.findByUser(u).map(StaffProfile::getId).orElse(null) : null;
        return new UserDto(u.getId(), u.getName(), u.getPhone(), u.getRole(),
                s == null ? null : s.getId(), s == null ? null : s.getName(), u.getFlatNumber(), staffId,
                u.getStatus(), u.getCreatedAt(), u.getAlternatePhone(), u.getResidentType(),
                u.getEmail(), u.isEmailVerified(), u.isMustChangePassword());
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
        Load load = load(p);
        Optional<StaffLeave> leave = coveringLeave(load.leaves(), day);
        List<DayAvailability> week = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = day.plusDays(i);
            week.add(new DayAvailability(d, statusOn(p, load, d), flatsOn(load.active(), d), jobsOn(load.active(), d)));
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
                week.get(0).status(), week,
                p.flatLimit(), flatsOn(load.active(), day), p.jobLimit(), jobsOn(load.active(), day),
                WorkHours.start(p.getCategory()), WorkHours.end(p.getCategory()));
    }

    /** Everything needed to work out availability, loaded once per staff member. */
    public record Load(List<StaffLeave> leaves, List<Engagement> active) {
    }

    public Load load(StaffProfile p) {
        return new Load(leaves.findByStaffOrderByFromDateDesc(p), engagements.findByStaffAndStatus(p, EngagementStatus.ACTIVE));
    }

    /**
     * Leave first (most specific), then weekly off day, then "fully booked": they switched off new work, or
     * their main limit is reached on that day (flats for cooks and maids, jobs for repair workers).
     */
    public DayStatus statusOn(StaffProfile p, Load load, LocalDate d) {
        if (coveringLeave(load.leaves(), d).isPresent()) {
            return DayStatus.ON_LEAVE;
        }
        if (!p.getWorkingDaySet().contains(d.getDayOfWeek())) {
            return DayStatus.OFF_DAY;
        }
        if (!p.isAvailableForWork()) {
            return DayStatus.FULLY_BOOKED;
        }
        boolean full = WorkHours.isRepair(p.getCategory())
                ? jobsOn(load.active(), d) >= p.jobLimit()
                : flatsOn(load.active(), d) >= p.flatLimit();
        return full ? DayStatus.FULLY_BOOKED : DayStatus.AVAILABLE;
    }

    public DayStatus statusOn(StaffProfile p, LocalDate d) {
        return statusOn(p, load(p), d);
    }

    // ---------------------------------------------------------------- capacity

    static boolean covers(Engagement e, LocalDate d) {
        return !e.getStartDate().isAfter(d) && (e.getEndDate() == null || !e.getEndDate().isBefore(d));
    }

    static boolean isFlat(Engagement e) {
        return e.getType() == EngagementType.REGULAR || e.getType() == EngagementType.TEMPORARY;
    }

    /** Flats (monthly or temporary) they work for on a day. */
    public static int flatsOn(List<Engagement> active, LocalDate d) {
        return (int) active.stream().filter(e -> isFlat(e) && covers(e, d)).count();
    }

    /** One-time jobs booked on a day. */
    public static int jobsOn(List<Engagement> active, LocalDate d) {
        return (int) active.stream().filter(e -> e.getType() == EngagementType.ONE_TIME && covers(e, d)).count();
    }

    /** Most flats at the same time anywhere in [from, to] (to null = open-ended). */
    public static int peakFlats(List<Engagement> active, LocalDate from, LocalDate to) {
        List<Engagement> flats = active.stream().filter(DtoMapper::isFlat)
                .filter(e -> (to == null || !e.getStartDate().isAfter(to)) && (e.getEndDate() == null || !e.getEndDate().isBefore(from)))
                .toList();
        int peak = flatsOn(flats, from);
        for (Engagement e : flats) { // the count only goes up on a start date
            if (e.getStartDate().isAfter(from)) {
                peak = Math.max(peak, flatsOn(flats, e.getStartDate()));
            }
        }
        return peak;
    }

    /** Most one-time jobs on any day in [from, to]. */
    public static int peakJobs(List<Engagement> active, LocalDate from, LocalDate to) {
        int peak = 0;
        for (LocalDate d = from; !d.isAfter(to) && d.isBefore(from.plusDays(31)); d = d.plusDays(1)) {
            peak = Math.max(peak, jobsOn(active, d));
        }
        return peak;
    }

    static Optional<StaffLeave> coveringLeave(List<StaffLeave> all, LocalDate d) {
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
                staff(e.getStaff(), shareContacts), e.getCreatedAt(), e.getVisitTime(), e.getSecondVisitTime(), e.getRate());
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
