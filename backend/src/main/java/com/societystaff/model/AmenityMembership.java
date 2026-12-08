package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Club membership is per flat: everyone living in the flat gets access.
 * Added by the admin directly (approved), or claimed by a resident who is already a
 * member: then it stays pending until the admin checks it against the office records.
 */
@Entity
@Table(name = "amenity_memberships",
        uniqueConstraints = @UniqueConstraint(columnNames = {"amenity_id", "flatNumber"}))
@Getter
@Setter
@NoArgsConstructor
public class AmenityMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Amenity amenity;

    @Column(nullable = false, length = 20)
    private String flatNumber;

    /** Null = no expiry. */
    private LocalDate validUntil;

    /** False while a resident's claim waits for the admin. */
    @Column(columnDefinition = "boolean default true not null")
    private boolean approved = true;

    /** Card / receipt number from the society office, if the resident has one. */
    @Column(length = 40)
    private String membershipNo;

    /** The resident who claimed it (null when the admin added it). */
    @ManyToOne(fetch = FetchType.LAZY)
    private User requestedBy;

    private LocalDateTime requestedAt;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(12) default 'ADMIN'")
    private MembershipSource source = MembershipSource.ADMIN;

    /** Last amount paid in the app, in rupees. */
    private Integer paidAmount;

    private LocalDateTime paidAt;
}
