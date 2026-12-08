package com.societystaff.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** One visit of a staff member to a society, recorded by the security guard. Replaces the paper register. */
@Entity
@Table(name = "gate_logs", indexes = {
        @Index(name = "idx_gate_society_entry", columnList = "society_id, entryTime"),
        @Index(name = "idx_gate_staff_entry", columnList = "staff_id, entryTime")
})
@Getter
@Setter
@NoArgsConstructor
public class GateLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private StaffProfile staff;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Society society;

    @Column(nullable = false)
    private LocalDateTime entryTime;

    private LocalDateTime exitTime;

    @ManyToOne(fetch = FetchType.LAZY)
    private User recordedBy;

    private String note;
}
