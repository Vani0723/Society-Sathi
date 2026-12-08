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
import java.util.stream.Stream;

/**
 * Society-wide information: directory, clubhouse, events and notice board.
 * <ul>
 *   <li>Residents, guards and the admin of a society see everything of their own society.</li>
 *   <li>Staff see the directory and "everyone" notices of the societies they work in.</li>
 *   <li>Only that society's admin can change anything.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class SocietyService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a");

    private final SocietyRepository societies;
    private final SocietyContactRepository contacts;
    private final AmenityRepository amenities;
    private final AmenityMembershipRepository memberships;
    private final SocietyEventRepository events;
    private final NoticeRepository notices;
    private final UserRepository users;
    private final StaffProfileRepository staffProfiles;
    private final NotificationService notifications;
    private final DtoMapper mapper;

    private record Access(Society society, User user, boolean admin, boolean staff) {
        boolean resident() {
            return user.getRole() == Role.RESIDENT;
        }
    }

    // ================================================================ directory

    @Transactional(readOnly = true)
    public DirectoryDto directory(User u, Long societyId) {
        Access a = access(u, societyId);
        List<GuardContact> guards = users.findBySocietyAndRoleAndStatusOrderByCreatedAtAsc(a.society(), Role.SECURITY, AccountStatus.ACTIVE)
                .stream().sorted(Comparator.comparing(User::getName))
                .map(g -> new GuardContact(g.getId(), g.getName(), g.getPhone())).toList();
        return new DirectoryDto(mapper.society(a.society()),
                contacts.findBySocietyOrderByCategoryAscNameAsc(a.society()).stream().map(mapper::contact).toList(), guards);
    }

    @Transactional
    public ContactDto saveContact(User u, Long societyId, Long contactId, ContactRequest req) {
        Access a = manage(u, societyId);
        SocietyContact c = contactId == null ? new SocietyContact() : owned(contacts.findById(contactId), a, "Contact");
        c.setSociety(a.society());
        c.setName(req.name().trim());
        c.setTitle(blankToNull(req.title()));
        c.setPhone(req.phone().trim());
        c.setCategory(req.category());
        c.setHours(blankToNull(req.hours()));
        return mapper.contact(contacts.save(c));
    }

    @Transactional
    public void deleteContact(User u, Long societyId, Long contactId) {
        Access a = manage(u, societyId);
        contacts.delete(owned(contacts.findById(contactId), a, "Contact"));
    }

    // ================================================================ clubhouse

    @Transactional(readOnly = true)
    public List<AmenityDto> amenities(User u, Long societyId) {
        Access a = noStaff(access(u, societyId));
        LocalDate today = LocalDate.now();
        return amenities.findBySocietyOrderByNameAsc(a.society()).stream().map(am -> {
            Boolean myAccess = null;
            LocalDate validUntil = null;
            boolean pending = false;
            if (a.resident()) {
                var m = forFlat(am, a.user().getFlatNumber());
                boolean valid = m.isPresent() && m.get().isApproved() && isCurrent(m.get(), today);
                pending = m.isPresent() && !m.get().isApproved();
                myAccess = !am.isMembersOnly() || valid;
                validUntil = valid ? m.get().getValidUntil() : null;
            }
            Long memberCount = a.resident() ? null : memberships.countByAmenityAndApprovedTrue(am);
            Long pendingCount = a.admin() ? memberships.countByAmenityAndApprovedFalse(am) : null;
            return new AmenityDto(am.getId(), am.getName(), am.getType(), am.getLocation(), am.getTimings(), am.getRules(),
                    am.isMembersOnly(), am.getStatus(), am.getStatusNote(), myAccess, validUntil, memberCount, pending, pendingCount,
                    am.getFeeMonthly(), am.getFeeQuarterly(), am.getFeeYearly());
        }).toList();
    }

    static boolean isCurrent(AmenityMembership m, LocalDate today) {
        return m.getValidUntil() == null || !m.getValidUntil().isBefore(today);
    }

    /**
     * Flat numbers are typed in many ways ("A-101", "a101", "A 101"): compare only letters and digits.
     */
    static String flatKey(String flat) {
        return flat == null ? "" : flat.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    /** The membership of a flat, however its number was written. */
    java.util.Optional<AmenityMembership> forFlat(Amenity am, String flat) {
        String key = flatKey(flat);
        return memberships.findByAmenity(am).stream().filter(m -> flatKey(m.getFlatNumber()).equals(key)).findFirst();
    }

    @Transactional
    public void saveAmenity(User u, Long societyId, Long amenityId, AmenityRequest req) {
        Access a = manage(u, societyId);
        Amenity am = amenityId == null ? new Amenity() : owned(amenities.findById(amenityId), a, "Facility");
        AmenityStatus before = am.getId() == null ? null : am.getStatus();
        am.setSociety(a.society());
        am.setName(req.name().trim());
        am.setType(req.type());
        am.setLocation(blankToNull(req.location()));
        am.setTimings(blankToNull(req.timings()));
        am.setRules(blankToNull(req.rules()));
        am.setMembersOnly(req.membersOnly());
        am.setStatus(req.status());
        am.setStatusNote(blankToNull(req.statusNote()));
        am.setFeeMonthly(positive(req.feeMonthly()));
        am.setFeeQuarterly(positive(req.feeQuarterly()));
        am.setFeeYearly(positive(req.feeYearly()));
        amenities.save(am);
        if (before != null && before != req.status()) {
            String msg = "%s is now %s%s".formatted(am.getName(), req.status().name().toLowerCase(),
                    am.getStatusNote() == null ? "." : ": " + am.getStatusNote());
            residentsAndGuards(a.society()).forEach(r -> notifications.notify(r, msg, "/society?tab=club"));
        }
    }

    @Transactional
    public void deleteAmenity(User u, Long societyId, Long amenityId) {
        Access a = manage(u, societyId);
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        memberships.deleteByAmenity(am);
        amenities.delete(am);
    }

    /** Guards use this at the pool/gym door: which flats may enter. */
    @Transactional(readOnly = true)
    public List<MemberDto> members(User u, Long societyId, Long amenityId) {
        Access a = access(u, societyId);
        if (!a.admin() && u.getRole() != Role.SECURITY) {
            throw ApiException.forbidden("Only the admin and security can see the member list");
        }
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        LocalDate today = LocalDate.now();
        // pending claims first so the admin sees them straight away
        return memberships.findByAmenityOrderByFlatNumberAsc(am).stream()
                .sorted(Comparator.comparing(AmenityMembership::isApproved))
                .map(m -> new MemberDto(m.getId(), m.getFlatNumber(), m.getValidUntil(),
                        m.isApproved() && isCurrent(m, today), flatResidents(a.society(), m.getFlatNumber()).stream().map(User::getName).toList(),
                        !m.isApproved(), m.getMembershipNo(),
                        m.getRequestedBy() == null ? null : m.getRequestedBy().getName(), m.getRequestedAt(),
                        m.getSource(), m.getPaidAmount(), m.getPaidAt()))
                .toList();
    }

    @Transactional
    public void addMember(User u, Long societyId, Long amenityId, MemberRequest req) {
        Access a = manage(u, societyId);
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        String flat = displayFlat(a.society(), req.flatNumber());
        AmenityMembership m = forFlat(am, flat).orElseGet(AmenityMembership::new);
        if (m.getId() == null || m.isApproved()) {
            m.setSource(MembershipSource.ADMIN);
        } else {
            m.setSource(MembershipSource.CLAIM); // admin filled in a resident's pending claim
        }
        m.setAmenity(am);
        m.setFlatNumber(flat);
        m.setValidUntil(req.validUntil());
        if (req.membershipNo() != null && !req.membershipNo().isBlank()) {
            m.setMembershipNo(req.membershipNo().trim());
        }
        m.setApproved(true);
        memberships.save(m);
        String msg = "Flat %s now has access to %s%s.".formatted(flat, am.getName(),
                req.validUntil() == null ? "" : " until " + req.validUntil().format(DateTimeFormatter.ofPattern("d MMM yyyy")));
        flatResidents(a.society(), flat).forEach(r -> notifications.notify(r, msg, "/society?tab=club"));
    }

    /**
     * The office's member list. Every flat on it gets access at once: no approvals needed.
     * Pending "I'm a member" claims from flats on the list are approved too.
     */
    @Transactional
    public ImportResult importMembers(User u, Long societyId, Long amenityId, MemberImport req) {
        Access a = manage(u, societyId);
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        LocalDate today = LocalDate.now();
        java.util.Map<String, AmenityMembership> existing = new java.util.HashMap<>();
        memberships.findByAmenity(am).forEach(m -> existing.put(flatKey(m.getFlatNumber()), m));
        java.util.Set<String> seen = new java.util.HashSet<>();
        int added = 0, updated = 0, unchanged = 0, claims = 0;
        List<String> problems = new java.util.ArrayList<>();
        int line = 1; // header is line 1 in the user's file
        for (MemberImportRow row : req.rows()) {
            line++;
            String key = flatKey(row.flat());
            if (key.isEmpty()) {
                problems.add("Row " + line + ": no flat number");
                continue;
            }
            if (!seen.add(key)) {
                problems.add("Row " + line + ": flat " + row.flat() + " appears twice, used the first row");
                continue;
            }
            if (row.validUntil() != null && row.validUntil().isBefore(today)) {
                problems.add("Row " + line + ": flat " + row.flat() + " expired on " + row.validUntil().format(DateTimeFormatter.ofPattern("d MMM yyyy")) + ", skipped");
                continue;
            }
            String flat = displayFlat(a.society(), row.flat());
            String cardNo = blankToNull(row.membershipNo());
            AmenityMembership m = existing.get(key);
            String msg = null;
            if (m == null) {
                m = new AmenityMembership();
                m.setAmenity(am);
                m.setFlatNumber(flat);
                m.setSource(MembershipSource.OFFICE_LIST);
                added++;
                msg = "Your flat is on the %s member list. You have access%s.";
            } else if (!m.isApproved()) {
                m.setSource(MembershipSource.CLAIM);
                claims++;
                msg = "Your %s membership is confirmed from the office records%s.";
            } else if (java.util.Objects.equals(m.getValidUntil(), row.validUntil())
                    && (cardNo == null || cardNo.equals(m.getMembershipNo()))) {
                unchanged++;
                continue;
            } else if (m.getSource() == MembershipSource.PAYMENT && m.getValidUntil() != null
                    && (row.validUntil() == null ? false : row.validUntil().isBefore(m.getValidUntil()))) {
                // Paid in the app for longer than the office list says: never cut paid access short.
                problems.add("Row " + line + ": flat " + flat + " paid in the app till "
                        + m.getValidUntil().format(DateTimeFormatter.ofPattern("d MMM yyyy")) + ", kept that date");
                unchanged++;
                continue;
            } else {
                if (m.getSource() == MembershipSource.ADMIN) {
                    m.setSource(MembershipSource.OFFICE_LIST);
                }
                updated++;
            }
            m.setApproved(true);
            m.setValidUntil(row.validUntil());
            if (cardNo != null) {
                m.setMembershipNo(cardNo);
            }
            memberships.save(m);
            if (msg != null) {
                String text = msg.formatted(am.getName(), row.validUntil() == null ? ""
                        : " till " + row.validUntil().format(DateTimeFormatter.ofPattern("d MMM yyyy")));
                flatResidents(a.society(), flat).forEach(r -> notifications.notify(r, text, "/society?tab=club"));
            }
        }
        return new ImportResult(added, updated, unchanged, claims, problems);
    }

    /** Use the way residents wrote their flat ("A-101") when the list says "a101". */
    String displayFlat(Society s, String typed) {
        String key = flatKey(typed);
        return users.findBySocietyAndRoleOrderByNameAsc(s, Role.RESIDENT).stream()
                .map(User::getFlatNumber).filter(f -> f != null && flatKey(f).equals(key))
                .findFirst().orElse(typed.trim().toUpperCase().replaceAll("[\\s_/]+", "-"));
    }

    @Transactional
    public void removeMember(User u, Long societyId, Long amenityId, Long memberId) {
        Access a = manage(u, societyId);
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        AmenityMembership m = membership(am, memberId);
        memberships.delete(m);
        if (!m.isApproved()) {
            String msg = "The office could not confirm your %s membership. Please check with the society office.".formatted(am.getName());
            flatResidents(a.society(), m.getFlatNumber()).forEach(r -> notifications.notify(r, msg, "/society?tab=club"));
        }
    }

    /** Admin confirms a resident's claim after checking the office records. */
    @Transactional
    public void approveMember(User u, Long societyId, Long amenityId, Long memberId) {
        Access a = manage(u, societyId);
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        AmenityMembership m = membership(am, memberId);
        if (m.isApproved()) {
            return;
        }
        m.setApproved(true);
        String msg = "Your %s membership is confirmed%s.".formatted(am.getName(),
                m.getValidUntil() == null ? "" : " (valid till " + m.getValidUntil().format(DateTimeFormatter.ofPattern("d MMM yyyy")) + ")");
        flatResidents(a.society(), m.getFlatNumber()).forEach(r -> notifications.notify(r, msg, "/society?tab=club"));
    }

    /** A resident whose flat is already a member: sends the claim to the admin. */
    @Transactional
    public void claimMembership(User u, Long societyId, Long amenityId, MembershipClaim req) {
        Access a = access(u, societyId);
        if (!a.resident()) {
            throw ApiException.forbidden("Only residents can add their membership");
        }
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        if (!am.isMembersOnly()) {
            throw ApiException.badRequest(am.getName() + " is open to all residents. No membership needed.");
        }
        LocalDate today = LocalDate.now();
        if (req.validUntil() != null && req.validUntil().isBefore(today)) {
            throw ApiException.badRequest("That membership has already expired. Renew it at the society office first.");
        }
        String flat = u.getFlatNumber();
        AmenityMembership m = forFlat(am, flat).orElseGet(AmenityMembership::new);
        if (m.getId() != null && m.isApproved() && isCurrent(m, today)) {
            throw ApiException.badRequest("Flat " + flat + " already has access to " + am.getName());
        }
        m.setAmenity(am);
        m.setFlatNumber(flat);
        m.setValidUntil(req.validUntil());
        m.setMembershipNo(req.membershipNo() == null || req.membershipNo().isBlank() ? null : req.membershipNo().trim());
        m.setApproved(false);
        m.setSource(MembershipSource.CLAIM);
        m.setRequestedBy(u);
        m.setRequestedAt(LocalDateTime.now());
        memberships.save(m);
        String msg = "%s (flat %s) says they are a %s member%s. Please confirm.".formatted(u.getName(), flat, am.getName(),
                m.getMembershipNo() == null ? "" : ", card no. " + m.getMembershipNo());
        users.findBySocietyAndRoleOrderByNameAsc(a.society(), Role.ADMIN)
                .forEach(ad -> notifications.notify(ad, msg, "/society?tab=club"));
    }

    /** A resident withdraws a claim that has not been confirmed yet. */
    @Transactional
    public void cancelClaim(User u, Long societyId, Long amenityId) {
        Access a = access(u, societyId);
        Amenity am = owned(amenities.findById(amenityId), a, "Facility");
        forFlat(am, u.getFlatNumber())
                .filter(m -> !m.isApproved())
                .ifPresent(memberships::delete);
    }

    private AmenityMembership membership(Amenity am, Long memberId) {
        return memberships.findById(memberId).filter(x -> x.getAmenity().getId().equals(am.getId()))
                .orElseThrow(() -> ApiException.notFound("Membership"));
    }

    List<User> flatResidents(Society s, String flat) {
        String key = flatKey(flat);
        return users.findBySocietyAndRoleOrderByNameAsc(s, Role.RESIDENT).stream()
                .filter(r -> r.getStatus() == AccountStatus.ACTIVE && flatKey(r.getFlatNumber()).equals(key)).toList();
    }

    private static Integer positive(Integer n) {
        return n == null || n <= 0 ? null : n;
    }

    // ================================================================ events

    @Transactional(readOnly = true)
    public List<EventDto> upcomingEvents(User u, Long societyId) {
        Access a = noStaff(access(u, societyId));
        return events.findUpcoming(a.society(), LocalDateTime.now(), LocalDate.now().atStartOfDay())
                .stream().map(mapper::event).toList();
    }

    @Transactional
    public EventDto createEvent(User u, Long societyId, EventRequest req) {
        Access a = manage(u, societyId);
        if (req.endTime() != null && !req.endTime().isAfter(req.startTime())) {
            throw ApiException.badRequest("The event must end after it starts");
        }
        if (req.startTime().isBefore(LocalDate.now().atStartOfDay())) {
            throw ApiException.badRequest("The event date is in the past");
        }
        SocietyEvent e = new SocietyEvent();
        e.setSociety(a.society());
        e.setTitle(req.title().trim());
        e.setDescription(blankToNull(req.description()));
        e.setLocation(blankToNull(req.location()));
        e.setStartTime(req.startTime());
        e.setEndTime(req.endTime());
        e.setCreatedBy(u);
        events.save(e);
        String msg = "New event: %s, %s%s".formatted(e.getTitle(), WHEN.format(e.getStartTime()),
                e.getLocation() == null ? "" : " at " + e.getLocation());
        residentsAndGuards(a.society()).forEach(r -> notifications.notify(r, msg, "/society?tab=events"));
        return mapper.event(e);
    }

    @Transactional
    public void deleteEvent(User u, Long societyId, Long eventId) {
        Access a = manage(u, societyId);
        events.delete(owned(events.findById(eventId), a, "Event"));
    }

    // ================================================================ notice board

    @Transactional(readOnly = true)
    public List<NoticeDto> notices(User u, Long societyId) {
        Access a = access(u, societyId);
        List<Notice> list = a.staff()
                ? notices.findTop100BySocietyAndAudienceOrderByPinnedDescCreatedAtDesc(a.society(), NoticeAudience.EVERYONE)
                : notices.findTop100BySocietyOrderByPinnedDescCreatedAtDesc(a.society());
        return list.stream().map(mapper::notice).toList();
    }

    @Transactional
    public NoticeDto postNotice(User u, Long societyId, NoticeRequest req) {
        Access a = manage(u, societyId);
        Notice n = new Notice();
        n.setSociety(a.society());
        n.setTitle(req.title().trim());
        n.setBody(req.body().trim());
        n.setCategory(req.category());
        n.setAudience(req.audience());
        n.setPinned(req.pinned());
        n.setCreatedBy(u);
        notices.save(n);

        String prefix = req.category() == NoticeCategory.URGENT ? "⚠ Urgent notice" : "📢 Notice";
        String msg = "%s from %s: %s".formatted(prefix, a.society().getName(), n.getTitle());
        residentsAndGuards(a.society()).forEach(r -> notifications.notify(r, msg, "/society?tab=notices"));
        // Staff are only disturbed for urgent notices meant for everyone (e.g. gate closures).
        if (req.audience() == NoticeAudience.EVERYONE && req.category() == NoticeCategory.URGENT) {
            staffProfiles.findServing(a.society()).forEach(p -> notifications.notify(p.getUser(), msg, "/society?tab=notices"));
        }
        return mapper.notice(n);
    }

    @Transactional
    public NoticeDto setPinned(User u, Long societyId, Long noticeId, boolean pinned) {
        Access a = manage(u, societyId);
        Notice n = owned(notices.findById(noticeId), a, "Notice");
        n.setPinned(pinned);
        return mapper.notice(n);
    }

    @Transactional
    public void deleteNotice(User u, Long societyId, Long noticeId) {
        Access a = manage(u, societyId);
        notices.delete(owned(notices.findById(noticeId), a, "Notice"));
    }

    // ================================================================ access rules

    /** For payments: the facility, checked to be in the caller's own society, and the caller a resident. */
    Amenity residentAmenity(User u, Long societyId, Long amenityId) {
        Access a = access(u, societyId);
        if (!a.resident()) {
            throw ApiException.forbidden("Only residents can buy a club membership");
        }
        return owned(amenities.findById(amenityId), a, "Facility");
    }

    private Access access(User u, Long societyId) {
        Society s = societies.findById(societyId).orElseThrow(() -> ApiException.notFound("Society"));
        if (u.getRole() == Role.STAFF) {
            StaffProfile p = staffProfiles.findByUser(u).orElseThrow(() -> ApiException.notFound("Staff profile"));
            if (p.getSocieties().stream().noneMatch(x -> x.getId().equals(societyId))) {
                throw ApiException.forbidden("You don't work in this society");
            }
            return new Access(s, u, false, true);
        }
        if (u.getSociety() == null || !u.getSociety().getId().equals(societyId)) {
            throw ApiException.forbidden("This is not your society");
        }
        return new Access(s, u, u.getRole() == Role.ADMIN, false);
    }

    private Access manage(User u, Long societyId) {
        Access a = access(u, societyId);
        if (!a.admin()) {
            throw ApiException.forbidden("Only the society admin can change this");
        }
        return a;
    }

    private static Access noStaff(Access a) {
        if (a.staff()) {
            throw ApiException.forbidden("This section is for residents of the society");
        }
        return a;
    }

    /** Loads an entity and checks it belongs to the caller's society (no editing other societies by id). */
    private static <T> T owned(java.util.Optional<T> found, Access a, String what) {
        T t = found.orElseThrow(() -> ApiException.notFound(what));
        Society s = switch (t) {
            case SocietyContact c -> c.getSociety();
            case Amenity am -> am.getSociety();
            case SocietyEvent e -> e.getSociety();
            case Notice n -> n.getSociety();
            default -> throw new IllegalArgumentException(what);
        };
        if (!s.getId().equals(a.society().getId())) {
            throw ApiException.notFound(what);
        }
        return t;
    }

    private List<User> residentsAndGuards(Society s) {
        return Stream.of(Role.RESIDENT, Role.SECURITY)
                .flatMap(r -> users.findBySocietyAndRoleAndStatusOrderByCreatedAtAsc(s, r, AccountStatus.ACTIVE).stream())
                .toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
