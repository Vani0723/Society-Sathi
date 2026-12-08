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
        Engagement e = new Engagement();
        e.setResident(resident);
        e.setStaff(staff);
        e.setType(req.type());
        e.setStartDate(req.startDate());
        e.setEndDate(req.endDate());
        e.setTiming(req.timing());
        e.setNote(req.note());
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
                            resident.getSociety().getName(), DAY.format(req.startDate()),
                            req.timing() == null || req.timing().isBlank() ? "" : ", " + req.timing()));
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

    private Engagement find(Long id) {
        return engagements.findById(id).orElseThrow(() -> ApiException.notFound("Booking"));
    }
}
