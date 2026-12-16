package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Any person who logs in: resident, staff member (cook/maid/repair), security guard or admin. */
@Entity
@Table(name = "app_users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** 10-digit mobile number, used as the login id. */
    @Column(nullable = false, unique = true, length = 15)
    private String phone;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** Residents and guards belong to one society. Staff link to societies through their profile. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Society society;

    private String flatNumber;

    /** Optional second number (family member, office...). */
    @Column(length = 15)
    private String alternatePhone;

    /** Residents only. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ResidentType residentType;

    /** Existing rows get ACTIVE through the column default when the column is added. */
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20) default 'ACTIVE'")
    private AccountStatus status = AccountStatus.ACTIVE;

    private LocalDateTime createdAt = LocalDateTime.now();

    /** For sign-up verification and password reset codes. */
    @Column(unique = true, length = 120)
    private String email;

    @Column(columnDefinition = "boolean default false not null")
    private boolean emailVerified;

    /** Set when the admin creates the account with a temporary password sent by email. */
    @Column(columnDefinition = "boolean default false not null")
    private boolean mustChangePassword;

    /** The temporary password stops working after this. */
    private LocalDateTime tempPasswordExpiresAt;
}
