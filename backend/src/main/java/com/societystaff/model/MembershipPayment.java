package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** One attempt to buy or renew a club membership in the app. */
@Entity
@Table(name = "membership_payments")
@Getter
@Setter
@NoArgsConstructor
public class MembershipPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Amenity amenity;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User user;

    @Column(nullable = false, length = 20)
    private String flatNumber;

    private int months;

    /** Rupees. Always worked out by the server from the facility's fees. */
    private int amount;

    /** "RAZORPAY", or "DEMO" when no payment keys are configured. */
    @Column(nullable = false, length = 12)
    private String provider;

    /** Gateway order id. */
    @Column(length = 60)
    private String orderId;

    /** Gateway payment id once paid. */
    @Column(length = 60)
    private String paymentRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentStatus status = PaymentStatus.CREATED;

    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime paidAt;
}
