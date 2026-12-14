package com.societystaff.config;

import com.societystaff.model.*;
import com.societystaff.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/** Demo data on first start so every screen can be tried. Password for all demo accounts: password123 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final String PASSWORD = "password123";

    private final SocietyRepository societies;
    private final UserRepository users;
    private final StaffProfileRepository staff;
    private final StaffLeaveRepository leaves;
    private final EngagementRepository engagements;
    private final PasswordEncoder encoder;
    private final SocietyContactRepository contacts;
    private final AmenityRepository amenities;
    private final AmenityMembershipRepository memberships;
    private final SocietyEventRepository events;
    private final NoticeRepository notices;

    @Override
    @Transactional
    public void run(String... args) {
        if (societies.count() == 0) {
            seedSocieties();
        }
        if (!users.existsByRole(Role.ADMIN)) {
            // Separate step so databases created before the admin role existed also get admins.
            List<Society> all = societies.findAll();
            for (int i = 0; i < all.size(); i++) {
                user("Admin - " + all.get(i).getName(), "930000000" + (i + 1), Role.ADMIN, all.get(i), null);
            }
            log.info("Seeded society admins 9300000001..{}", all.size());
        }
        seedStaffRates();
        seedClubFees();
        seedNewResident();
        if (contacts.count() == 0) {
            // Separate step so databases created before the community features also get demo content.
            societies.findAll().forEach(this::seedCommunity);
            log.info("Seeded directory, clubhouse, events and notices");
        }
    }

    /** Demo rates and weekly availability (only fills staff that have none yet). */
    private void seedStaffRates() {
        rates("9200000001", 3000, 150, 250, "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY", "EVENING");
        rates("9200000002", 3500, 200, 300, "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY", "MORNING,AFTERNOON");
        rates("9200000003", 1500, 100, 200, "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY", "MORNING,AFTERNOON");
        rates("9200000004", null, 600, 300, "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY", "MORNING,AFTERNOON,EVENING");
        rates("9200000005", null, 600, 250, "MONDAY,TUESDAY,WEDNESDAY,FRIDAY,SATURDAY,SUNDAY", "MORNING,AFTERNOON,EVENING");
    }

    private void rates(String phone, Integer monthly, Integer daily, Integer perVisit, String days, String slots) {
        staff.findByUser_Phone(phone).filter(p -> p.getDailyRate() == null && p.getPerVisitRate() == null).ifPresent(p -> {
            if (p.getExpectedMonthlyRate() == null) {
                p.setExpectedMonthlyRate(monthly);
            }
            p.setDailyRate(daily);
            p.setPerVisitRate(perVisit);
            p.setWorkingDays(days);
            p.setFreeSlots(slots);
        });
    }

    private void seedCommunity(Society s) {
        contact(s, "Society office", "Maintenance & bills", "02012345678", ContactCategory.OFFICE, "Mon-Sat 10 AM - 6 PM");
        contact(s, "Mr. Kulkarni", "Secretary", "9811111111", ContactCategory.COMMITTEE, null);
        contact(s, "Mrs. Iyer", "Treasurer", "9822222222", ContactCategory.COMMITTEE, null);
        contact(s, "Main gate", "Gate cabin landline", "02087654321", ContactCategory.SECURITY, "24x7");
        contact(s, "Society plumber", "On call", "9833333333", ContactCategory.MAINTENANCE, "8 AM - 8 PM");
        contact(s, "Society electrician", "On call", "9844444444", ContactCategory.MAINTENANCE, "8 AM - 8 PM");
        contact(s, "Ambulance", null, "108", ContactCategory.EMERGENCY, "24x7");
        contact(s, "Police", null, "112", ContactCategory.EMERGENCY, "24x7");
        contact(s, "Fire brigade", null, "101", ContactCategory.EMERGENCY, "24x7");

        Amenity pool = amenity(s, "Swimming pool", AmenityType.POOL, "Clubhouse, ground floor", "6-9 AM, 5-8 PM · closed Mondays",
                "Swimming costume and cap required. Children under 12 with an adult. No food in the pool area.", true,
                AmenityStatus.OPEN, null);
        Amenity gym = amenity(s, "Gym", AmenityType.GYM, "Clubhouse, 1st floor", "5:30 AM - 10 PM",
                "Carry a towel. Wipe equipment after use. Sports shoes only.", true, AmenityStatus.OPEN, null);
        amenity(s, "Badminton court", AmenityType.COURT, "Behind B wing", "6 AM - 10 PM",
                "Book 1-hour slots at the gate register. Non-marking shoes only.", false, AmenityStatus.OPEN, null);
        amenity(s, "Children's play area", AmenityType.PLAY_AREA, "Central garden", "6 AM - 9 PM", null, false,
                AmenityStatus.MAINTENANCE, "Swing being repaired till Friday");
        amenity(s, "Party hall", AmenityType.HALL, "Clubhouse, 2nd floor", "Book at the society office",
                "₹1500 per booking. Music off by 10 PM.", false, AmenityStatus.OPEN, null);

        if (s.getName().startsWith("Green Park")) {
            membership(pool, "A-101", LocalDate.now().plusMonths(6));
            membership(gym, "A-101", null);
            membership(gym, "B-204", LocalDate.now().plusMonths(1));
        }

        LocalDate today = LocalDate.now();
        event(s, "Christmas & New Year party", "Music, games and dinner for all residents. Kids' fancy-dress at 7 PM.",
                "Clubhouse lawn", LocalDate.of(today.getYear(), 12, 31).atTime(19, 0), LocalDate.of(today.getYear(), 12, 31).atTime(23, 30));
        event(s, "Monthly society meeting", "Agenda: water tank cleaning, parking stickers, CCTV upgrade.",
                "Party hall", today.plusDays(5).atTime(11, 0), today.plusDays(5).atTime(12, 30));
        event(s, "Yoga session", "Free session with a certified trainer. Bring your own mat.",
                "Clubhouse lawn", today.plusDays(2).atTime(LocalTime.of(7, 0)), today.plusDays(2).atTime(8, 0));

        notice(s, "Water supply cut on Saturday 10 AM - 2 PM", "Tank cleaning in all wings. Please store water on Friday night.",
                NoticeCategory.MAINTENANCE, NoticeAudience.RESIDENTS, true);
        notice(s, "Gate 2 closed tomorrow", "Gate 2 will be closed for repairs. All visitors and staff please use the main gate.",
                NoticeCategory.URGENT, NoticeAudience.EVERYONE, false);
        notice(s, "Maintenance dues for December", "Please pay by the 10th at the society office or by UPI. Late fee ₹100 after that.",
                NoticeCategory.GENERAL, NoticeAudience.RESIDENTS, false);
        notice(s, "Staff entry with gate pass", "All cooks, maids and workers must show their SocietySathi gate pass QR at the main gate.",
                NoticeCategory.RULES, NoticeAudience.EVERYONE, false);
    }

    /** A resident added by the office, still on the temporary password: shows the forced password change. */
    private void seedNewResident() {
        if (users.existsByPhone("9100000004")) {
            return;
        }
        societies.findAll().stream().filter(s -> s.getName().startsWith("Green Park")).findFirst().ifPresent(s -> {
            User u = user("Kabir (Flat D-401)", "9100000004", Role.RESIDENT, s, "D-401");
            u.setPasswordHash(encoder.encode("welcome123"));
            u.setMustChangePassword(true);
            u.setTempPasswordExpiresAt(LocalDateTime.now().plusYears(5));
            users.save(u);
            log.info("Seeded new-resident demo 9100000004 / welcome123 (must change password)");
        });
    }

    /** Demo membership fees, so residents can join the pool and gym in the app. */
    private void seedClubFees() {
        List<Amenity> all = amenities.findAll();
        if (all.stream().anyMatch(a -> a.getFeeMonthly() != null || a.getFeeQuarterly() != null || a.getFeeYearly() != null)) {
            return;
        }
        for (Amenity a : all) {
            if (!a.isMembersOnly()) {
                continue;
            }
            if (a.getType() == AmenityType.POOL) {
                a.setFeeMonthly(600);
                a.setFeeQuarterly(1600);
                a.setFeeYearly(6000);
            } else if (a.getType() == AmenityType.GYM) {
                a.setFeeMonthly(500);
                a.setFeeQuarterly(1350);
                a.setFeeYearly(5000);
            }
        }
        amenities.saveAll(all);
    }

    private void contact(Society s, String name, String title, String phone, ContactCategory cat, String hours) {
        SocietyContact c = new SocietyContact();
        c.setSociety(s);
        c.setName(name);
        c.setTitle(title);
        c.setPhone(phone);
        c.setCategory(cat);
        c.setHours(hours);
        contacts.save(c);
    }

    private Amenity amenity(Society s, String name, AmenityType type, String location, String timings, String rules,
                            boolean membersOnly, AmenityStatus status, String statusNote) {
        Amenity a = new Amenity();
        a.setSociety(s);
        a.setName(name);
        a.setType(type);
        a.setLocation(location);
        a.setTimings(timings);
        a.setRules(rules);
        a.setMembersOnly(membersOnly);
        a.setStatus(status);
        a.setStatusNote(statusNote);
        return amenities.save(a);
    }

    private void membership(Amenity a, String flat, LocalDate validUntil) {
        AmenityMembership m = new AmenityMembership();
        m.setAmenity(a);
        m.setFlatNumber(flat);
        m.setValidUntil(validUntil);
        memberships.save(m);
    }

    private void event(Society s, String title, String description, String location, LocalDateTime start, LocalDateTime end) {
        SocietyEvent e = new SocietyEvent();
        e.setSociety(s);
        e.setTitle(title);
        e.setDescription(description);
        e.setLocation(location);
        e.setStartTime(start);
        e.setEndTime(end);
        events.save(e);
    }

    private void notice(Society s, String title, String body, NoticeCategory category, NoticeAudience audience, boolean pinned) {
        Notice n = new Notice();
        n.setSociety(s);
        n.setTitle(title);
        n.setBody(body);
        n.setCategory(category);
        n.setAudience(audience);
        n.setPinned(pinned);
        n.setCreatedBy(users.findBySocietyAndRoleOrderByNameAsc(s, Role.ADMIN).stream().findFirst().orElse(null));
        notices.save(n);
    }

    private void seedSocieties() {
        List<Society> list = societies.saveAll(List.of(
                new Society("Green Park Residency", "Lane 4, near college gate", "Demo City"),
                new Society("Sunrise Apartments", "Main road, opposite park", "Demo City"),
                new Society("Lakeview Heights", "Behind bus stand", "Demo City")));
        Society green = list.get(0);
        Society sunrise = list.get(1);

        user("Gate Security - Green Park", "9000000001", Role.SECURITY, green, null);
        user("Gate Security - Sunrise", "9000000002", Role.SECURITY, sunrise, null);

        User riya = user("Riya (Flat A-101)", "9100000001", Role.RESIDENT, green, "A-101");
        user("Aman (Flat B-204)", "9100000002", Role.RESIDENT, green, "B-204");

        user("Neha (Flat C-302, new)", "9100000003", Role.RESIDENT, green, "C-302").setStatus(AccountStatus.PENDING);

        StaffProfile sunita = staff("Sunita Devi", "9200000001", StaffCategory.COOK,
                "North Indian, tiffin, rotis", 8, 3000, "Varanasi", Set.of(green, sunrise));
        staff("Lakshmi", "9200000002", StaffCategory.COOK,
                "South Indian, North Indian", 5, 3500, "Local", Set.of(green));
        staff("Kamla", "9200000003", StaffCategory.MAID,
                "Sweeping, mopping, utensils", 10, 1500, "Local", Set.of(green, sunrise));
        staff("Raju Electrician", "9200000004", StaffCategory.ELECTRICIAN,
                "Wiring, fans, geysers, inverter", 12, null, "Local", Set.of(green, sunrise, list.get(2)));
        staff("Salim Plumber", "9200000005", StaffCategory.PLUMBER,
                "Leakage, taps, motor fitting", 7, null, "Local", Set.of(green));

        sunita.setVerified(true);
        sunita.setVerifiedBy(green);

        // Sunita is Riya's cook and goes home for the winter holidays.
        Engagement e = new Engagement();
        e.setResident(riya);
        e.setStaff(sunita);
        e.setType(EngagementType.REGULAR);
        e.setStatus(EngagementStatus.ACTIVE);
        e.setStartDate(LocalDate.now().minusMonths(3));
        e.setTiming("8-9 AM and 7-8 PM");
        engagements.save(e);

        StaffLeave leave = new StaffLeave();
        leave.setStaff(sunita);
        leave.setFromDate(LocalDate.of(LocalDate.now().getYear(), 12, 20));
        leave.setToDate(LocalDate.of(LocalDate.now().getYear() + 1, 1, 15));
        leave.setReason("Going home for winter holidays");
        leaves.save(leave);

        log.info("Seeded demo data. Log in with any demo phone number and password '{}'", PASSWORD);
    }

    private User user(String name, String phone, Role role, Society society, String flat) {
        User u = new User();
        u.setName(name);
        u.setPhone(phone);
        u.setPasswordHash(encoder.encode(PASSWORD));
        u.setRole(role);
        u.setSociety(society);
        u.setFlatNumber(flat);
        return users.save(u);
    }

    private StaffProfile staff(String name, String phone, StaffCategory category, String skills,
                               int experience, Integer rate, String hometown, Set<Society> serves) {
        StaffProfile p = new StaffProfile();
        p.setUser(user(name, phone, Role.STAFF, null, null));
        p.setCategory(category);
        p.setSkills(skills);
        p.setExperienceYears(experience);
        p.setExpectedMonthlyRate(rate);
        p.setHometown(hometown);
        p.getSocieties().addAll(serves);
        return staff.save(p);
    }
}
