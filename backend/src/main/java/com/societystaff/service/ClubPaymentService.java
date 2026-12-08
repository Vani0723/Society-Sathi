package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.*;
import com.societystaff.model.*;
import com.societystaff.payment.RazorpayGateway;
import com.societystaff.repository.AmenityMembershipRepository;
import com.societystaff.repository.MembershipPaymentRepository;
import com.societystaff.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Joining or renewing a members-only facility in the app. Once the payment is verified the
 * membership is active straight away: the admin never has to approve it.
 */
@Service
@RequiredArgsConstructor
public class ClubPaymentService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy");

    private final SocietyService society;
    private final AmenityMembershipRepository memberships;
    private final MembershipPaymentRepository payments;
    private final UserRepository users;
    private final RazorpayGateway razorpay;
    private final NotificationService notifications;

    @Transactional
    public PaymentOrder start(User u, Long societyId, Long amenityId, JoinRequest req) {
        Amenity am = society.residentAmenity(u, societyId, amenityId);
        if (!am.isMembersOnly()) {
            throw ApiException.badRequest(am.getName() + " is open to all residents. No membership needed.");
        }
        Integer fee = am.feeFor(req.months());
        if (fee == null) {
            throw ApiException.badRequest("This plan isn't offered for " + am.getName() + ". Ask the society office.");
        }
        LocalDate until = newValidUntil(am, u.getFlatNumber(), req.months());

        MembershipPayment p = new MembershipPayment();
        p.setAmenity(am);
        p.setUser(u);
        p.setFlatNumber(u.getFlatNumber());
        p.setMonths(req.months());
        p.setAmount(fee);
        p.setProvider(razorpay.enabled() ? "RAZORPAY" : "DEMO");
        payments.save(p);
        if (razorpay.enabled()) {
            p.setOrderId(razorpay.createOrder(fee, "club-" + p.getId()));
        }
        return new PaymentOrder(p.getId(), p.getProvider(), p.getOrderId(), razorpay.enabled() ? razorpay.keyId() : null,
                fee, req.months(), am.getName(), until, u.getName(), u.getPhone());
    }

    @Transactional
    public PaymentResult confirm(User u, Long societyId, Long paymentId, PaymentConfirm req) {
        MembershipPayment p = payments.findById(paymentId)
                .filter(x -> x.getUser().getId().equals(u.getId()))
                .filter(x -> x.getAmenity().getSociety().getId().equals(societyId))
                .orElseThrow(() -> ApiException.notFound("Payment"));
        Amenity am = p.getAmenity();
        if (p.getStatus() == PaymentStatus.PAID) { // double tap / retry: already done
            AmenityMembership m = society.forFlat(am, p.getFlatNumber()).orElseThrow();
            return new PaymentResult(am.getName(), p.getAmount(), m.getValidUntil());
        }
        if (p.getStatus() != PaymentStatus.CREATED) {
            throw ApiException.badRequest("This payment was not completed. Please start again.");
        }
        if ("RAZORPAY".equals(p.getProvider())) {
            if (!p.getOrderId().equals(req.razorpayOrderId())
                    || !razorpay.verify(p.getOrderId(), req.razorpayPaymentId(), req.razorpaySignature())) {
                p.setStatus(PaymentStatus.FAILED);
                throw ApiException.badRequest("We couldn't verify this payment. If money was taken, contact the society office.");
            }
            p.setPaymentRef(req.razorpayPaymentId());
        } else if (razorpay.enabled()) {
            // A demo order made before real keys were added must not grant access for free.
            p.setStatus(PaymentStatus.FAILED);
            throw ApiException.badRequest("Please start the payment again.");
        } else {
            p.setPaymentRef("demo-" + p.getId());
        }

        LocalDate until = newValidUntil(am, p.getFlatNumber(), p.getMonths());
        AmenityMembership m = society.forFlat(am, p.getFlatNumber()).orElseGet(AmenityMembership::new);
        m.setAmenity(am);
        if (m.getFlatNumber() == null) {
            m.setFlatNumber(p.getFlatNumber());
        }
        m.setApproved(true);
        m.setValidUntil(until);
        m.setSource(MembershipSource.PAYMENT);
        m.setRequestedBy(u);
        m.setRequestedAt(LocalDateTime.now());
        m.setPaidAmount(p.getAmount());
        m.setPaidAt(LocalDateTime.now());
        memberships.save(m);
        p.setStatus(PaymentStatus.PAID);
        p.setPaidAt(LocalDateTime.now());

        String forFlat = "Payment of ₹%,d received. Flat %s is a %s member till %s."
                .formatted(p.getAmount(), m.getFlatNumber(), am.getName(), until.format(DAY));
        society.flatResidents(am.getSociety(), m.getFlatNumber()).forEach(r -> notifications.notify(r, forFlat, "/society?tab=club"));
        String forAdmin = "%s (flat %s) paid ₹%,d in the app for %s, %d month%s (till %s). Access given automatically."
                .formatted(u.getName(), m.getFlatNumber(), p.getAmount(), am.getName(), p.getMonths(), p.getMonths() == 1 ? "" : "s", until.format(DAY));
        users.findBySocietyAndRoleOrderByNameAsc(am.getSociety(), Role.ADMIN).forEach(a -> notifications.notify(a, forAdmin, "/society?tab=club"));
        return new PaymentResult(am.getName(), p.getAmount(), until);
    }

    /** Renewing adds the months on top of a current membership; otherwise they start today. */
    private LocalDate newValidUntil(Amenity am, String flat, int months) {
        LocalDate today = LocalDate.now();
        var current = society.forFlat(am, flat).filter(AmenityMembership::isApproved)
                .filter(m -> SocietyService.isCurrent(m, today));
        if (current.isPresent() && current.get().getValidUntil() == null) {
            throw ApiException.badRequest("Your flat already has " + am.getName() + " access with no end date.");
        }
        LocalDate from = current.map(AmenityMembership::getValidUntil).orElse(today);
        return from.plusMonths(months);
    }
}
