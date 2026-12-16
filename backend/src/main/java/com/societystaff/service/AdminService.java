package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.*;
import com.societystaff.model.*;
import com.societystaff.repository.GateLogRepository;
import com.societystaff.repository.PushSubscriptionRepository;
import com.societystaff.repository.StaffProfileRepository;
import com.societystaff.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * A society admin (secretary / committee member) manages their own society only:
 * approves residents, creates guard accounts, and verifies staff who work there.
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private static final Set<Role> MANAGEABLE = Set.of(Role.RESIDENT, Role.SECURITY);

    private final UserRepository users;
    private final StaffProfileRepository staffProfiles;
    private final GateLogRepository gateLogs;
    private final PasswordEncoder encoder;
    private final NotificationService notifications;
    private final DtoMapper mapper;
    private final LiveEventService live;
    private final PushSubscriptionRepository pushSubscriptions;
    private final com.societystaff.messaging.EmailService email;
    private final AuthService auth;

    /** Shown in the email so new residents know where to log in. */
    @org.springframework.beans.factory.annotation.Value("${app.public-url:}")
    private String publicUrl;

    private static final int TEMP_PASSWORD_DAYS = 7;
    private static final String TEMP_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

    @Transactional(readOnly = true)
    public AdminSummary summary(User admin) {
        Society s = societyOf(admin);
        List<StaffProfile> serving = staffProfiles.findServing(s);
        LocalDate today = LocalDate.now();
        return new AdminSummary(s.getName(),
                users.countBySocietyAndRoleAndStatus(s, Role.RESIDENT, AccountStatus.PENDING),
                users.countBySocietyAndRoleAndStatus(s, Role.RESIDENT, AccountStatus.ACTIVE),
                users.countBySocietyAndRoleAndStatus(s, Role.SECURITY, AccountStatus.ACTIVE),
                serving.size(),
                serving.stream().filter(StaffProfile::isVerified).count(),
                gateLogs.countBySocietyAndExitTimeIsNull(s),
                gateLogs.countBySocietyAndEntryTimeBetween(s, today.atStartOfDay(), today.plusDays(1).atStartOfDay()));
    }

    // ---------- residents ----------

    @Transactional(readOnly = true)
    public List<UserDto> residents(User admin, AccountStatus status) {
        Society s = societyOf(admin);
        List<User> list = status == null
                ? users.findBySocietyAndRoleOrderByNameAsc(s, Role.RESIDENT)
                : users.findBySocietyAndRoleAndStatusOrderByCreatedAtAsc(s, Role.RESIDENT, status);
        return list.stream().map(mapper::user).toList();
    }

    @Transactional
    public UserDto approve(User admin, Long userId) {
        User u = managedUser(admin, userId);
        if (u.getStatus() != AccountStatus.PENDING) {
            throw ApiException.conflict("This account is not waiting for approval");
        }
        u.setStatus(AccountStatus.ACTIVE);
        notifications.notify(u, "Welcome! Your account for %s was approved by the society admin.".formatted(u.getSociety().getName()));
        return mapper.user(u);
    }

    /** A new resident added by the office: login = phone, temporary password by email, own password on first login. */
    @Transactional
    public ResidentCredentials createResident(User admin, CreateResidentRequest req) {
        if (users.existsByPhone(req.phone())) {
            throw ApiException.conflict("This phone number already has an account");
        }
        User u = new User();
        u.setName(req.name().trim());
        u.setPhone(req.phone());
        u.setRole(Role.RESIDENT);
        u.setSociety(societyOf(admin));
        u.setFlatNumber(req.flatNumber().trim().toUpperCase());
        u.setEmail(auth.claimEmail(req.email(), u));
        u.setStatus(AccountStatus.ACTIVE);
        return issueTemporaryPassword(u, true);
    }

    /** Locked out: the office sends a new temporary password to the resident's email (or shows it if there is none). */
    @Transactional
    public ResidentCredentials resetPassword(User admin, Long userId) {
        User u = managedUser(admin, userId);
        live.disconnect(u.getId());
        return issueTemporaryPassword(u, false);
    }

    private ResidentCredentials issueTemporaryPassword(User u, boolean isNew) {
        StringBuilder temp = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            temp.append(TEMP_ALPHABET.charAt(RANDOM.nextInt(TEMP_ALPHABET.length())));
        }
        java.time.LocalDateTime until = java.time.LocalDateTime.now().plusDays(TEMP_PASSWORD_DAYS);
        u.setPasswordHash(encoder.encode(temp));
        u.setMustChangePassword(true);
        u.setTempPasswordExpiresAt(until);
        users.save(u);

        String where = publicUrl == null || publicUrl.isBlank() ? "the SocietySathi app" : publicUrl.trim();
        String text = "Hi " + u.getName() + ",\n\n"
                + (isNew
                    ? "Welcome to %s on SocietySathi! The society office has created your account.".formatted(u.getSociety().getName())
                    : "The society office has reset your SocietySathi password.")
                + "\n\nLog in at: %s\nMobile number: %s\nTemporary password: %s\n\n".formatted(where, u.getPhone(), temp)
                + "This password works for %d days. You'll choose your own password right after logging in.\n\n".formatted(TEMP_PASSWORD_DAYS)
                + "If you didn't expect this email, please tell your society office.\n\n- SocietySathi";
        String subject = isNew ? "Your SocietySathi login" : "Your new SocietySathi password";
        String to = u.getEmail();
        boolean sent = to != null && !to.isBlank() && email.send(to, subject, text);
        return new ResidentCredentials(mapper.user(u), sent, sent ? to : null,
                sent ? null : temp.toString(), sent ? null : text, until);
    }

    // ---------- guards ----------

    @Transactional(readOnly = true)
    public List<UserDto> guards(User admin) {
        return users.findBySocietyAndRoleOrderByNameAsc(societyOf(admin), Role.SECURITY).stream().map(mapper::user).toList();
    }

    @Transactional
    public UserDto createGuard(User admin, CreateGuardRequest req) {
        if (users.existsByPhone(req.phone())) {
            throw ApiException.conflict("This phone number is already registered");
        }
        User g = new User();
        g.setName(req.name().trim());
        g.setPhone(req.phone());
        g.setPasswordHash(encoder.encode(req.password()));
        g.setRole(Role.SECURITY);
        g.setSociety(societyOf(admin));
        g.setStatus(AccountStatus.ACTIVE);
        return mapper.user(users.save(g));
    }

    // ---------- enable / disable (residents and guards; rejecting a sign-up = disabling it) ----------

    @Transactional
    public UserDto setEnabled(User admin, Long userId, boolean enabled) {
        User u = managedUser(admin, userId);
        u.setStatus(enabled ? AccountStatus.ACTIVE : AccountStatus.DISABLED);
        if (!enabled) {
            live.disconnect(u.getId());
            pushSubscriptions.deleteByUser(u);
        }
        return mapper.user(u);
    }

    // ---------- staff verification ----------

    @Transactional(readOnly = true)
    public List<StaffDto> staff(User admin) {
        // Admins need phone numbers to call staff in for ID verification.
        return staffProfiles.findServing(societyOf(admin)).stream().map(p -> mapper.staff(p, true)).toList();
    }

    @Transactional
    public StaffDto setVerified(User admin, Long staffId, boolean verified) {
        Society s = societyOf(admin);
        StaffProfile p = staffProfiles.findById(staffId).orElseThrow(() -> ApiException.notFound("Staff"));
        if (p.getSocieties().stream().noneMatch(x -> x.getId().equals(s.getId()))) {
            throw ApiException.forbidden("This person does not work in your society");
        }
        if (!verified && p.getVerifiedBy() != null && !p.getVerifiedBy().getId().equals(s.getId())) {
            throw ApiException.forbidden("Verified by another society; only that society's admin can remove it");
        }
        p.setVerified(verified);
        p.setVerifiedBy(verified ? s : null);
        if (verified) {
            notifications.notify(p.getUser(), "Your ID was verified by %s. Residents will now see a ✔ Verified badge on your profile."
                    .formatted(s.getName()));
        }
        return mapper.staff(p, true);
    }

    /** A user of the admin's own society whom the admin may manage (resident or guard, never another admin). */
    private User managedUser(User admin, Long userId) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (u.getSociety() == null || !u.getSociety().getId().equals(societyOf(admin).getId())) {
            throw ApiException.forbidden("This person is not in your society");
        }
        if (!MANAGEABLE.contains(u.getRole())) {
            throw ApiException.forbidden("You can only manage residents and security guards");
        }
        return u;
    }

    private Society societyOf(User admin) {
        if (admin.getSociety() == null) {
            throw ApiException.badRequest("Your admin account is not linked to a society");
        }
        return admin.getSociety();
    }
}
