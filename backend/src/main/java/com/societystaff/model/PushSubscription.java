package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** A browser/device that agreed to receive push alerts for a user. One user can have several devices. */
@Entity
@Table(name = "push_subscriptions")
@Getter
@Setter
@NoArgsConstructor
public class PushSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User user;

    /** URL of the browser vendor's push service for this device. */
    @Column(nullable = false, unique = true, length = 700)
    private String endpoint;

    /** Device's public key (base64url, uncompressed P-256 point). */
    @Column(nullable = false, length = 120)
    private String p256dh;

    /** Device's auth secret (base64url, 16 bytes). */
    @Column(nullable = false, length = 40)
    private String auth;

    private LocalDateTime createdAt = LocalDateTime.now();
}
