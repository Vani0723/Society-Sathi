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

    @Value("${app.jwt.expiry-hours}")
    private long expiryHours;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() != Role.RESIDENT && req.role() != Role.STAFF) {
            // Security guards and admins are created by the society, not by self sign-up.
            throw ApiException.badRequest("You can sign up as a resident or as staff only");
        }
        if (users.existsByPhone(req.phone())) {
            throw ApiException.conflict("This phone number is already registered");
        }
        User u = new User();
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
            // Residents must be approved by their society admin so outsiders cannot pose as residents.
            u.setStatus(AccountStatus.PENDING);
            users.save(u);
            users.findBySocietyAndRoleOrderByNameAsc(u.getSociety(), Role.ADMIN).forEach(admin ->
                    notifications.notify(admin, "New resident sign-up waiting for approval: %s, flat %s (%s)."
                            .formatted(u.getName(), u.getFlatNumber(), u.getPhone())));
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
        return new AuthResponse(token(u), mapper.user(u));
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
