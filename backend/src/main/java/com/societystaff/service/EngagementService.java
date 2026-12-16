package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.EngagementDto;
import com.societystaff.dto.Dtos.EngagementRequest;
import com.societystaff.model.*;
import com.societystaff.repository.EngagementRepository;
import com.societystaff.repository.StaffProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;

/** Hiring flow: resident requests, staff accepts or rejects, either side can end it. */
@Service
@RequiredArgsConstructor
public class EngagementService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM");

    private final EngagementRepository engagements;
    private final StaffProfileRepository staffProfiles;
    private final NotificationService notifications;
    private final DtoMapper mapper;

    @Transactional
    public EngagementDto request(User resident, EngagementRequest req) {
        StaffProfile staff = staffProfiles.findById(req.staffId()).orElseThrow(() -> ApiException.notFound("Staff"));
        boolean existing = Boolean.TRUE.equals(req.alreadyWorking());
        if (existing && req.startDate().isAfter(LocalDate.now())) {
            throw ApiException.badRequest("For someone who already works for you, the start date can't be in the future");
        }
        if (!existing && req.startDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Start date cannot be in the past");
        }
        if (req.type() != EngagementType.REGULAR && req.endDate() == null) {
            throw ApiException.badRequest("Temporary and one-time work needs an end date");
        }
        if (req.endDate() != null && req.endDate().isBefore(req.startDate())) {
            throw ApiException.badRequest("End date cannot be before start date");
        }
        if (engagements.existsByResidentAndStaffAndStatusIn(resident, staff,
                EnumSet.of(EngagementStatus.REQUESTED, EngagementStatus.ACTIVE))) {
            throw ApiException.conflict("You already have a pending or active booking with this person");
        }
        if (!existing && req.visitTime() == null) {
            throw ApiException.badRequest("Please choose what time they should come");
        }
        checkTime(staff, req.visitTime());
        checkTime(staff, req.secondVisitTime());
        if (req.type() == EngagementType.ONE_TIME && req.secondVisitTime() != null) {
            throw ApiException.badRequest("A one-time job has one visit time");
        }
        Integer rate = rateFor(staff, req.type());
        if (!existing) {
            checkAvailable(staff, req.type(), req.startDate());
            if (rate == null) {
                throw ApiException.badRequest("%s doesn't offer %s work. Pick another option."
                        .formatted(staff.getUser().getName(), PLAN.get(req.type())));
            }
            if (req.price() == null) {
                throw ApiException.badRequest("Please choose a price option");
            }
            if (!req.price().equals(rate)) {
                throw ApiException.conflict("%s's %s rate is now %s. Please check and send again."
                        .formatted(staff.getUser().getName(), PLAN.get(req.type()), "₹" + rate));
            }
            // Someone who already works for the resident is confirmed even when "full": they are already counted in real life.
            ensureRoom(staff, req.type(), req.startDate(), req.endDate(), false);
        }
        Engagement e = new Engagement();
        e.setResident(resident);
        e.setStaff(staff);
        e.setType(req.type());
        e.setStartDate(req.startDate());
        e.setEndDate(req.endDate());
        e.setTiming(req.timing());
        e.setNote(req.note());
        e.setVisitTime(req.visitTime());
        e.setSecondVisitTime(req.secondVisitTime());
        e.setRate(rate);
        engagements.save(e);

        if (existing) {
            // The staff member confirms, so nobody can add a stranger and track their gate entries.
            e.setNote(((req.note() == null || req.note().isBlank()) ? "" : req.note() + " · ") + "Already working here");
            notifications.notify(staff.getUser(), "%s (flat %s, %s) says you already work for them since %s. Please confirm in the app."
                    .formatted(resident.getName(), resident.getFlatNumber(), resident.getSociety().getName(),
                            DateTimeFormatter.ofPattern("d MMM yyyy").format(req.startDate())));
        } else {
            notifications.notify(staff.getUser(), "New %s work request from %s, flat %s, %s (from %s%s). Open the app to accept."
                    .formatted(req.type().name().toLowerCase().replace('_', '-'), resident.getName(), resident.getFlatNumber(),
                            resident.getSociety().getName(), DAY.format(req.startDate()), when(e)));
        }
        return mapper.engagement(e);
    }

    @Transactional(readOnly = true)
    public List<EngagementDto> mine(User u) {
        List<Engagement> list = switch (u.getRole()) {
            case RESIDENT -> engagements.findByResidentOrderByCreatedAtDesc(u);
            case STAFF -> engagements.findByStaffOrderByCreatedAtDesc(
                    staffProfiles.findByUser(u).orElseThrow(() -> ApiException.notFound("Staff profile")));
            default -> List.of();
        };
        return list.stream().map(mapper::engagement).toList();
    }

    @Transactional
    public EngagementDto respond(User staffUser, Long id, boolean accept) {
        Engagement e = find(id);
        if (!e.getStaff().getUser().getId().equals(staffUser.getId())) {
            throw ApiException.forbidden("This request is not for you");
        }
        if (e.getStatus() != EngagementStatus.REQUESTED) {
            throw ApiException.conflict("This request was already " + e.getStatus().name().toLowerCase());
        }
        boolean alreadyWorking = e.getNote() != null && e.getNote().endsWith("Already working here");
        if (accept && !alreadyWorking) {
            ensureRoom(e.getStaff(), e.getType(), e.getStartDate(), e.getEndDate(), true);
        }
        e.setStatus(accept ? EngagementStatus.ACTIVE : EngagementStatus.REJECTED);
        notifications.notify(e.getResident(), accept
                ? "%s accepted your request. Starting %s. Phone: %s".formatted(
                staffUser.getName(), DAY.format(e.getStartDate()), staffUser.getPhone())
                : "%s could not take up your request. Try someone else from the Find staff page.".formatted(staffUser.getName()));
        return mapper.engagement(e);
    }

    /** Resident or staff ends the arrangement (or withdraws a pending request). */
    @Transactional
    public EngagementDto end(User u, Long id) {
        Engagement e = find(id);
        boolean isResident = e.getResident().getId().equals(u.getId());
        boolean isStaff = e.getStaff().getUser().getId().equals(u.getId());
        if (!isResident && !isStaff) {
            throw ApiException.forbidden("Not your booking");
        }
        switch (e.getStatus()) {
            case REQUESTED -> e.setStatus(EngagementStatus.CANCELLED);
            case ACTIVE -> e.setStatus(EngagementStatus.ENDED);
            default -> throw ApiException.conflict("This booking is already closed");
        }
        e.setEndDate(e.getEndDate() == null || e.getEndDate().isAfter(LocalDate.now()) ? LocalDate.now() : e.getEndDate());
        User other = isResident ? e.getStaff().getUser() : e.getResident();
        notifications.notify(other, "%s ended the work arrangement (%s, flat %s)."
                .formatted(u.getName(), DtoMapper.label(e.getStaff().getCategory()), e.getResident().getFlatNumber()));
        return mapper.engagement(e);
    }

    /** Visits must be within the hours the category may work (cooks/maids 7 AM, repairs 9 AM, until 9 PM). */
    private static void checkTime(StaffProfile staff, LocalTime t) {
        if (t != null && !WorkHours.allows(staff.getCategory(), t)) {
            throw ApiException.badRequest(WorkHours.describe(staff.getCategory()) + ". Please pick a time in between.");
        }
    }

    private static final java.util.Map<EngagementType, String> PLAN = java.util.Map.of(
            EngagementType.REGULAR, "monthly", EngagementType.TEMPORARY, "per-day", EngagementType.ONE_TIME, "per-visit");

    /** The staff member's own rate for a booking type: monthly, per day or per visit. */
    static Integer rateFor(StaffProfile s, EngagementType type) {
        return switch (type) {
            case REGULAR -> s.getExpectedMonthlyRate();
            case TEMPORARY -> s.getDailyRate();
            case ONE_TIME -> s.getPerVisitRate();
        };
    }

    /** No requests starting on a day they are on leave, off, or not taking new work. Limits are checked by ensureRoom. */
    private void checkAvailable(StaffProfile staff, EngagementType type, LocalDate start) {
        String name = staff.getUser().getName();
        if (!staff.isAvailableForWork()) {
            throw ApiException.conflict(name + " isn't taking new work right now. Try someone else.");
        }
        if (mapper.leaveOn(staff, start).isPresent()) {
            throw ApiException.badRequest("%s is on leave on %s. Pick another date.".formatted(name, DAY.format(start)));
        }
        if (!staff.getWorkingDaySet().contains(start.getDayOfWeek())) {
            throw ApiException.badRequest("%s doesn't work on %ss. Pick another date.".formatted(name,
                    start.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)));
        }
    }

    /** The staff member's own limits: how many flats at once, and how many one-time jobs a day. */
    private void ensureRoom(StaffProfile staff, EngagementType type, LocalDate start, LocalDate end, boolean forStaff) {
        List<Engagement> active = engagements.findByStaffAndStatus(staff, EngagementStatus.ACTIVE);
        String name = staff.getUser().getName();
        if (type == EngagementType.ONE_TIME) {
            if (DtoMapper.peakJobs(active, start, end == null ? start : end) >= staff.jobLimit()) {
                throw ApiException.conflict(forStaff
                        ? "You already have %d job%s that day, your limit. Raise it under My profile → Work profile, or decline."
                                .formatted(staff.jobLimit(), staff.jobLimit() == 1 ? "" : "s")
                        : "%s is fully booked on %s (takes %d job%s a day). Try another day or someone else."
                                .formatted(name, DAY.format(start), staff.jobLimit(), staff.jobLimit() == 1 ? "" : "s"));
            }
        } else if (DtoMapper.peakFlats(active, start, end) >= staff.flatLimit()) {
            throw ApiException.conflict(forStaff
                    ? "You already work for %d flats, your limit. Raise it under My profile → Work profile, or decline."
                            .formatted(staff.flatLimit())
                    : "%s already works for %d flats, the most they take. Try someone else, or a one-time visit."
                            .formatted(name, staff.flatLimit()));
        }
    }

    /** ", 8:00 AM" or ", 8:00 AM & 7:00 PM", or the old free-text timing. */
    private static String when(Engagement e) {
        if (e.getVisitTime() != null) {
            return ", " + WorkHours.time(e.getVisitTime())
                    + (e.getSecondVisitTime() == null ? "" : " & " + WorkHours.time(e.getSecondVisitTime()));
        }
        return e.getTiming() == null || e.getTiming().isBlank() ? "" : ", " + e.getTiming();
    }

    private Engagement find(Long id) {
        return engagements.findById(id).orElseThrow(() -> ApiException.notFound("Booking"));
    }
}
