package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Notice board post by the society admin. */
@Entity
@Table(name = "notices")
@Getter
@Setter
@NoArgsConstructor
public class Notice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Society society;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 3000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NoticeCategory category = NoticeCategory.GENERAL;

    /** EVERYONE also shows it to staff who work in the society (e.g. "Gate 2 closed tomorrow"). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NoticeAudience audience = NoticeAudience.RESIDENTS;

    private boolean pinned;

    @ManyToOne(fetch = FetchType.LAZY)
    private User createdBy;

    private LocalDateTime createdAt = LocalDateTime.now();
}
