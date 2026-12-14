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

    @PostMapping("/auth/verify-email")
    public AuthResponse verifyEmail(@Valid @RequestBody VerifyCodeRequest req) {
        return auth.verifyEmail(req);
    }

    @PostMapping("/auth/resend-code")
    public Verification resendCode(@Valid @RequestBody PhoneRequest req) {
        return auth.resendVerification(req);
    }

    @PostMapping("/auth/forgot-password")
    public ForgotPasswordResult forgotPassword(@Valid @RequestBody PhoneRequest req) {
        return auth.forgotPassword(req);
    }

    @PostMapping("/auth/reset-password")
    public AuthResponse resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        return auth.resetPassword(req);
    }

    /** Allowed while the account still has its temporary password (everything else is blocked). */
    @PostMapping("/auth/set-password")
    public UserDto setPassword(@Valid @RequestBody SetPasswordRequest req) {
        return auth.setFirstPassword(currentUser.getAny(), req);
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
