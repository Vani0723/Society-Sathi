package com.societystaff.web;

import com.societystaff.dto.Dtos.*;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.ClubPaymentService;
import com.societystaff.service.SocietyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Directory, clubhouse, events and notice board of one society. Permissions are checked in SocietyService. */
@RestController
@RequestMapping("/api/societies/{sid}")
@RequiredArgsConstructor
public class SocietyController {

    private final SocietyService society;
    private final ClubPaymentService payments;
    private final CurrentUser currentUser;

    // ---- directory
    @GetMapping("/directory")
    public DirectoryDto directory(@PathVariable Long sid) {
        return society.directory(currentUser.get(), sid);
    }

    @PostMapping("/contacts")
    public ContactDto addContact(@PathVariable Long sid, @Valid @RequestBody ContactRequest req) {
        return society.saveContact(currentUser.get(), sid, null, req);
    }

    @PutMapping("/contacts/{id}")
    public ContactDto updateContact(@PathVariable Long sid, @PathVariable Long id, @Valid @RequestBody ContactRequest req) {
        return society.saveContact(currentUser.get(), sid, id, req);
    }

    @DeleteMapping("/contacts/{id}")
    public void deleteContact(@PathVariable Long sid, @PathVariable Long id) {
        society.deleteContact(currentUser.get(), sid, id);
    }

    // ---- clubhouse
    @GetMapping("/amenities")
    public List<AmenityDto> amenities(@PathVariable Long sid) {
        return society.amenities(currentUser.get(), sid);
    }

    @PostMapping("/amenities")
    public void addAmenity(@PathVariable Long sid, @Valid @RequestBody AmenityRequest req) {
        society.saveAmenity(currentUser.get(), sid, null, req);
    }

    @PutMapping("/amenities/{id}")
    public void updateAmenity(@PathVariable Long sid, @PathVariable Long id, @Valid @RequestBody AmenityRequest req) {
        society.saveAmenity(currentUser.get(), sid, id, req);
    }

    @DeleteMapping("/amenities/{id}")
    public void deleteAmenity(@PathVariable Long sid, @PathVariable Long id) {
        society.deleteAmenity(currentUser.get(), sid, id);
    }

    @GetMapping("/amenities/{id}/members")
    public List<MemberDto> members(@PathVariable Long sid, @PathVariable Long id) {
        return society.members(currentUser.get(), sid, id);
    }

    @PostMapping("/amenities/{id}/members")
    public void addMember(@PathVariable Long sid, @PathVariable Long id, @Valid @RequestBody MemberRequest req) {
        society.addMember(currentUser.get(), sid, id, req);
    }

    @PostMapping("/amenities/{id}/members/{memberId}/approve")
    public void approveMember(@PathVariable Long sid, @PathVariable Long id, @PathVariable Long memberId) {
        society.approveMember(currentUser.get(), sid, id, memberId);
    }

    @PostMapping("/amenities/{id}/members/import")
    public ImportResult importMembers(@PathVariable Long sid, @PathVariable Long id, @Valid @RequestBody MemberImport req) {
        return society.importMembers(currentUser.get(), sid, id, req);
    }

    @PostMapping("/amenities/{id}/join")
    public PaymentOrder join(@PathVariable Long sid, @PathVariable Long id, @Valid @RequestBody JoinRequest req) {
        return payments.start(currentUser.get(), sid, id, req);
    }

    @PostMapping("/payments/{paymentId}/confirm")
    public PaymentResult confirmPayment(@PathVariable Long sid, @PathVariable Long paymentId, @RequestBody PaymentConfirm req) {
        return payments.confirm(currentUser.get(), sid, paymentId, req);
    }

    @PostMapping("/amenities/{id}/my-membership")
    public void claimMembership(@PathVariable Long sid, @PathVariable Long id, @Valid @RequestBody MembershipClaim req) {
        society.claimMembership(currentUser.get(), sid, id, req);
    }

    @DeleteMapping("/amenities/{id}/my-membership")
    public void cancelClaim(@PathVariable Long sid, @PathVariable Long id) {
        society.cancelClaim(currentUser.get(), sid, id);
    }

    @DeleteMapping("/amenities/{id}/members/{memberId}")
    public void removeMember(@PathVariable Long sid, @PathVariable Long id, @PathVariable Long memberId) {
        society.removeMember(currentUser.get(), sid, id, memberId);
    }

    // ---- events
    @GetMapping("/events")
    public List<EventDto> events(@PathVariable Long sid) {
        return society.upcomingEvents(currentUser.get(), sid);
    }

    @PostMapping("/events")
    public EventDto addEvent(@PathVariable Long sid, @Valid @RequestBody EventRequest req) {
        return society.createEvent(currentUser.get(), sid, req);
    }

    @DeleteMapping("/events/{id}")
    public void deleteEvent(@PathVariable Long sid, @PathVariable Long id) {
        society.deleteEvent(currentUser.get(), sid, id);
    }

    // ---- notice board
    @GetMapping("/notices")
    public List<NoticeDto> notices(@PathVariable Long sid) {
        return society.notices(currentUser.get(), sid);
    }

    @PostMapping("/notices")
    public NoticeDto postNotice(@PathVariable Long sid, @Valid @RequestBody NoticeRequest req) {
        return society.postNotice(currentUser.get(), sid, req);
    }

    @PutMapping("/notices/{id}/pin")
    public NoticeDto pin(@PathVariable Long sid, @PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return society.setPinned(currentUser.get(), sid, id, Boolean.TRUE.equals(body.get("pinned")));
    }

    @DeleteMapping("/notices/{id}")
    public void deleteNotice(@PathVariable Long sid, @PathVariable Long id) {
        society.deleteNotice(currentUser.get(), sid, id);
    }
}
