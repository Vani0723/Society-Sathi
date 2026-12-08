package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A club / common facility: pool, gym, courts, party hall... */
@Entity
@Table(name = "amenities")
@Getter
@Setter
@NoArgsConstructor
public class Amenity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Society society;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmenityType type;

    private String location;

    /** e.g. "6-9 AM, 5-9 PM · closed Mondays". */
    private String timings;

    @Column(length = 1000)
    private String rules;

    /** When true, only flats with a valid membership may use it. */
    private boolean membersOnly;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmenityStatus status = AmenityStatus.OPEN;

    /** e.g. "Closed for cleaning till Friday". */
    private String statusNote;

    /** Membership fees in rupees for joining in the app. Null = that plan is not offered. */
    private Integer feeMonthly;
    private Integer feeQuarterly;
    private Integer feeYearly;

    /** Fee for a plan of 1, 3 or 12 months, or null if not offered. */
    public Integer feeFor(int months) {
        return switch (months) {
            case 1 -> feeMonthly;
            case 3 -> feeQuarterly;
            case 12 -> feeYearly;
            default -> null;
        };
    }

    public boolean sellsMemberships() {
        return membersOnly && (feeMonthly != null || feeQuarterly != null || feeYearly != null);
    }
}
