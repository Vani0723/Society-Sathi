package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.PasswordChange;
import com.societystaff.dto.Dtos.ProfileUpdate;
import com.societystaff.dto.Dtos.UserDto;
import com.societystaff.model.Role;
import com.societystaff.model.User;
import com.societystaff.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Editing one's own account. The phone number is the login id and the flat number decides
 * which society data a resident sees, so neither can be changed here (the admin can re-register).
 */
@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final DtoMapper mapper;

    @Transactional
    public UserDto update(User current, ProfileUpdate req) {
        User u = users.findById(current.getId()).orElseThrow();
        u.setName(req.name().trim());
        u.setAlternatePhone(req.alternatePhone() == null || req.alternatePhone().isBlank() ? null : req.alternatePhone());
        if (u.getRole() == Role.RESIDENT) {
            u.setResidentType(req.residentType());
        }
        return mapper.user(u);
    }

    @Transactional
    public void changePassword(User current, PasswordChange req) {
        User u = users.findById(current.getId()).orElseThrow();
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("Current password is wrong");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
    }
}
