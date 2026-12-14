package com.societystaff.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "staff_profiles")
@Getter
@Setter
@NoArgsConstructor
public class StaffProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StaffCategory category;

    /** e.g. "North Indian, South Indian, tiffin" or "AC repair, wiring". */
    private String skills;

    private Integer experienceYears;

    /** Regular work, per month. */
    private Integer expectedMonthlyRate;

    /** Temporary work (e.g. while someone's usual cook is away), per day. */
    private Integer dailyRate;

    /** One-time job / single visit (repairs, deep cleaning, a party). */
    private Integer perVisitRate;

    /** Days of the week they work, e.g. "MONDAY,TUESDAY,...". Existing rows default to every day. */
    @Column(length = 80)
    @ColumnDefault("'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY'")
    private String workingDays = "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY";

    /** Parts of the day still free for new work, e.g. "MORNING,EVENING". */
    @Column(length = 40)
    @ColumnDefault("'MORNING,AFTERNOON,EVENING'")
    private String freeSlots = "MORNING,AFTERNOON,EVENING";

    /** How many flats they will serve regularly (monthly / temporary) at the same time. Null = default. */
    private Integer maxFlats;

    /** How many one-time jobs they take on one day. Null = default. */
    private Integer maxJobsPerDay;

    private String hometown;

    @Column(length = 1000)
    private String about;

    /** Staff can switch this off when they have no free slots. */
    private boolean availableForWork = true;

    /** Set by a society admin after checking ID (Aadhaar etc.). */
    @Column(columnDefinition = "boolean default false")
    private boolean verified;

    /** The society whose admin verified this person. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Society verifiedBy;

    /** Societies this person works in or is willing to work in. */
    @ManyToMany
    @JoinTable(name = "staff_societies",
            joinColumns = @JoinColumn(name = "staff_id"),
            inverseJoinColumns = @JoinColumn(name = "society_id"))
    private Set<Society> societies = new HashSet<>();

    public Set<DayOfWeek> getWorkingDaySet() {
        return parse(workingDays, DayOfWeek.class);
    }

    public void setWorkingDaySet(java.util.Collection<DayOfWeek> days) {
        this.workingDays = join(days.isEmpty() ? EnumSet.allOf(DayOfWeek.class) : EnumSet.copyOf(days));
    }

    public Set<TimeSlot> getFreeSlotSet() {
        return parse(freeSlots, TimeSlot.class);
    }

    public void setFreeSlotSet(java.util.Collection<TimeSlot> slots) {
        this.freeSlots = slots.isEmpty() ? "" : join(EnumSet.copyOf(slots));
    }

    private static <E extends Enum<E>> Set<E> parse(String csv, Class<E> type) {
        Set<E> out = EnumSet.noneOf(type);
        if (csv == null) {
            return type == DayOfWeek.class ? EnumSet.allOf(type) : out;
        }
        Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(s -> out.add(Enum.valueOf(type, s)));
        return out;
    }

    private static String join(Set<? extends Enum<?>> values) {
        return String.join(",", values.stream().map(Enum::name).toList());
    }

    /** Defaults until the staff member sets their own: home help works for flats, repair workers do jobs. */
    public int flatLimit() {
        if (maxFlats != null) {
            return maxFlats;
        }
        return switch (category) {
            case COOK -> 5;
            case MAID -> 6;
            default -> 2;
        };
    }

    public int jobLimit() {
        if (maxJobsPerDay != null) {
            return maxJobsPerDay;
        }
        return WorkHours.isRepair(category) ? 4 : 2;
    }
}
