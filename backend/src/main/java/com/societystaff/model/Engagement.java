package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A resident hiring a staff member: regular, temporary (e.g. while the usual cook is away) or one-time (repairs). */
@Entity
@Table(name = "engagements")
@Getter
@Setter
@NoArgsConstructor
public class Engagement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User resident;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private StaffProfile staff;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EngagementType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EngagementStatus status = EngagementStatus.REQUESTED;

    @Column(nullable = false)
    private LocalDate startDate;

    /** Null for open-ended regular work. */
    private LocalDate endDate;

    /** Free text such as "about an hour"; older bookings kept their timing only here. */
    private String timing;

    /** When the staff member should come (must be within working hours). */
    private java.time.LocalTime visitTime;

    /** Optional second daily visit, e.g. a cook for lunch and dinner. */
    private java.time.LocalTime secondVisitTime;

    /** Agreed rate in rupees for the booking type (per month, per day or per visit), fixed when the request is made. */
    private Integer rate;

    @Column(length = 1000)
    private String note;

    private LocalDateTime createdAt = LocalDateTime.now();
}
