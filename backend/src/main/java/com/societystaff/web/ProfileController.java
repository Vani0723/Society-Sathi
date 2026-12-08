package com.societystaff.web;

import com.societystaff.dto.Dtos.PasswordChange;
import com.societystaff.dto.Dtos.ProfileUpdate;
import com.societystaff.dto.Dtos.UserDto;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profiles;
    private final CurrentUser currentUser;

    @PutMapping
    public UserDto update(@Valid @RequestBody ProfileUpdate req) {
        return profiles.update(currentUser.get(), req);
    }

    @PostMapping("/password")
    public void changePassword(@Valid @RequestBody PasswordChange req) {
        profiles.changePassword(currentUser.get(), req);
    }
}
