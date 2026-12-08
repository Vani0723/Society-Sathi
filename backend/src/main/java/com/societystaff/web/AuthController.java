package com.societystaff.web;

import com.societystaff.dto.Dtos.*;
import com.societystaff.service.AuthService;
import com.societystaff.service.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    @PostMapping("/auth/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @GetMapping("/auth/me")
    public UserDto me() {
        return auth.me(currentUser.getAny());
    }

    @GetMapping("/societies")
    public List<SocietyDto> societies() {
        return auth.societies();
    }
}
