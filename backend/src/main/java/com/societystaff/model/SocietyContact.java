package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A number in the society directory: office, committee member, plumber on call, ambulance... */
@Entity
@Table(name = "society_contacts")
@Getter
@Setter
@NoArgsConstructor
public class SocietyContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Society society;

    @Column(nullable = false)
    private String name;

    /** e.g. "Society office", "Secretary", "Main gate landline". */
    private String title;

    @Column(nullable = false, length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContactCategory category;

    /** e.g. "Mon-Sat 10 AM - 6 PM". */
    private String hours;
}
