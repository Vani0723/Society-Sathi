package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.*;
import com.societystaff.model.*;
import com.societystaff.repository.SocietyRepository;
import com.societystaff.repository.StaffProfileRepository;
import com.societystaff.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final SocietyRepository societies;
    private final StaffProfileRepository staffProfiles;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwtEncoder;
    private final DtoMapper mapper;
    private final NotificationService notifications;
    private final CodeService codes;

    @Value("${app.jwt.expiry-hours}")
    private long expiryHours;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() != Role.RESIDENT && req.role() != Role.STAFF) {
            // Security guards and admins are created by the society, not by self sign-up.
            throw ApiException.badRequest("You can sign up as a resident or as staff only");
        }
        User u = users.findByPhone(req.phone()).orElse(null);
        if (u != null && !(u.getStatus() == AccountStatus.UNVERIFIED && req.role() == Role.RESIDENT)) {
            throw ApiException.conflict("This phone number is already registered. Log in, or use “Forgot password”.");
        }
        if (u == null) {
            u = new User();
        }
        // else: an earlier sign-up that never confirmed its email: start it again with the new details.
        u.setName(req.name().trim());
        u.setPhone(req.phone());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(req.role());

        if (req.role() == Role.RESIDENT) {
            if (req.societyId() == null || req.flatNumber() == null || req.flatNumber().isBlank()) {
                throw ApiException.badRequest("Society and flat number are required for residents");
            }
            u.setSociety(societies.findById(req.societyId()).orElseThrow(() -> ApiException.notFound("Society")));
            u.setFlatNumber(req.flatNumber().trim().toUpperCase());
            // No admin approval needed: the resident proves their email with a code, then they're in.
            u.setEmail(claimEmail(req.email(), u));
            u.setEmailVerified(false);
            u.setStatus(AccountStatus.UNVERIFIED);
            users.save(u);
            CodeService.Sent sent = codes.send(u, CodePurpose.VERIFY_EMAIL);
            return new AuthResponse(null, null, new Verification(u.getPhone(), sent.emailMasked(), sent.demoCode(), sent.resendInSeconds()));
        } else {
            if (req.category() == null) {
                throw ApiException.badRequest("Please choose your work type (cook, maid, electrician...)");
            }
            users.save(u);
            StaffProfile p = new StaffProfile();
            p.setUser(u);
            p.setCategory(req.category());
            p.setExperienceYears(req.experienceYears());
            p.setExpectedMonthlyRate(req.expectedMonthlyRate());
            p.setHometown(req.hometown());
            p.setSkills(req.skills());
            p.setAbout(req.about());
            p.setDailyRate(req.dailyRate());
            p.setPerVisitRate(req.perVisitRate());
            if (req.workingDays() != null) {
                p.setWorkingDaySet(req.workingDays());
            }
            if (req.freeSlots() != null) {
                p.setFreeSlotSet(req.freeSlots());
            }
            p.setMaxFlats(req.maxFlats());
            p.setMaxJobsPerDay(req.maxJobsPerDay());
            if (req.societyIds() != null) {
                p.getSocieties().addAll(societies.findAllById(req.societyIds()));
            }
            staffProfiles.save(p);
        }
        return new AuthResponse(token(u), mapper.user(u));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User u = users.findByPhone(req.phone().trim())
                .filter(found -> encoder.matches(req.password(), found.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Wrong phone number or password"));
        if (u.getStatus() == AccountStatus.DISABLED) {
            throw ApiException.forbidden("This account has been disabled. Please contact your society admin.");
        }
        if (u.getStatus() == AccountStatus.UNVERIFIED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Please confirm your email first.", "EMAIL_NOT_VERIFIED");
        }
        if (u.isMustChangePassword() && u.getTempPasswordExpiresAt() != null
                && u.getTempPasswordExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Your temporary password has expired. Ask your society office to send you a new one.", "TEMP_PASSWORD_EXPIRED");
        }
        return new AuthResponse(token(u), mapper.user(u));
    }

    /** Sign-up step 2: the 6-digit code from the email. Logs the resident in. */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse verifyEmail(VerifyCodeRequest req) {
        User u = users.findByPhone(req.phone().trim())
                .orElseThrow(() -> ApiException.badRequest("No sign-up found for this number"));
        if (u.getStatus() != AccountStatus.UNVERIFIED) {
            throw ApiException.badRequest("This account is already confirmed. Please log in.");
        }
        codes.check(u, CodePurpose.VERIFY_EMAIL, req.code());
        u.setEmailVerified(true);
        u.setStatus(AccountStatus.ACTIVE);
        // The admin hears about it and can remove anyone who doesn't live there.
        users.findBySocietyAndRoleOrderByNameAsc(u.getSociety(), Role.ADMIN).forEach(admin ->
                notifications.notify(admin, "New resident joined: %s, flat %s (%s). If they don't live there, disable them under Residents."
                        .formatted(u.getName(), u.getFlatNumber(), u.getPhone()), "/admin/residents"));
        return new AuthResponse(token(u), mapper.user(u));
    }

    @Transactional
    public Verification resendVerification(PhoneRequest req) {
        User u = users.findByPhone(req.phone())
                .filter(x -> x.getStatus() == AccountStatus.UNVERIFIED)
                .orElseThrow(() -> ApiException.badRequest("No unconfirmed sign-up for this number"));
        CodeService.Sent sent = codes.send(u, CodePurpose.VERIFY_EMAIL);
        return new Verification(u.getPhone(), sent.emailMasked(), sent.demoCode(), sent.resendInSeconds());
    }

    /** Sends a reset code to the account's email. Says the same thing whether or not the number exists. */
    @Transactional
    public ForgotPasswordResult forgotPassword(PhoneRequest req) {
        User u = users.findByPhone(req.phone())
                .filter(x -> x.getEmail() != null && x.getStatus() != AccountStatus.DISABLED)
                .orElse(null);
        if (u == null) {
            return new ForgotPasswordResult("If this number has an email on file, a code is on its way. "
                    + "No email on your account? Ask your society office to send you a new password.", null, null, null);
        }
        CodeService.Sent sent = codes.send(u, CodePurpose.RESET_PASSWORD);
        return new ForgotPasswordResult("We sent a code to " + sent.emailMasked() + ".", sent.emailMasked(), sent.demoCode(), sent.resendInSeconds());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse resetPassword(ResetPasswordRequest req) {
        User u = users.findByPhone(req.phone().trim())
                .orElseThrow(() -> ApiException.badRequest("Wrong code"));
        codes.check(u, CodePurpose.RESET_PASSWORD, req.code());
        setNewPassword(u, req.newPassword());
        if (u.getStatus() == AccountStatus.UNVERIFIED) { // the code proves the email too
            u.setEmailVerified(true);
            u.setStatus(AccountStatus.ACTIVE);
        }
        if (u.getEmail() != null) {
            u.setEmailVerified(true);
        }
        return u.getStatus() == AccountStatus.ACTIVE
                ? new AuthResponse(token(u), mapper.user(u))
                : new AuthResponse(null, mapper.user(u));
    }

    /** First login with the temporary password from the email: choose your own before using the app. */
    @Transactional
    public UserDto setFirstPassword(User current, SetPasswordRequest req) {
        User u = users.findById(current.getId()).orElseThrow();
        if (!u.isMustChangePassword()) {
            throw ApiException.badRequest("Use “Change password” in your profile instead");
        }
        if (encoder.matches(req.newPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("Choose a new password, not the temporary one");
        }
        setNewPassword(u, req.newPassword());
        return mapper.user(u);
    }

    private void setNewPassword(User u, String password) {
        u.setPasswordHash(encoder.encode(password));
        u.setMustChangePassword(false);
        u.setTempPasswordExpiresAt(null);
    }

    /**
     * Lower-cased email, checked to be free. An email held by someone else's never-confirmed sign-up is
     * released, so an abandoned or mistyped sign-up can't block the real owner.
     */
    String claimEmail(String raw, User self) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("Email is required, so we can send you a code");
        }
        String email = raw.trim().toLowerCase();
        users.findByEmailIgnoreCase(email).filter(o -> !o.getId().equals(self.getId())).ifPresent(other -> {
            if (other.getStatus() != AccountStatus.UNVERIFIED) {
                throw ApiException.conflict("This email is already used by another account");
            }
            other.setEmail(null);
            users.saveAndFlush(other);
        });
        return email;
    }

    @Transactional(readOnly = true)
    public UserDto me(User u) {
        return mapper.user(u);
    }

    @Transactional(readOnly = true)
    public List<SocietyDto> societies() {
        return societies.findAll().stream().map(mapper::society).toList();
    }

    private String token(User u) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("society-staff")
                .subject(String.valueOf(u.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(expiryHours, ChronoUnit.HOURS))
                .claim("role", u.getRole().name())
                .claim("name", u.getName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
