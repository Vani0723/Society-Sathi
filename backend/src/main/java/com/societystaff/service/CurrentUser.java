package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.model.AccountStatus;
import com.societystaff.model.User;
import com.societystaff.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** Resolves the logged-in user from the JWT subject. */
@Component
@RequiredArgsConstructor
public class CurrentUser {

    private final UserRepository users;

    /** The logged-in user, who must be approved and not disabled. Use this everywhere except /auth/me. */
    public User get() {
        User u = getAny();
        if (u.getStatus() == AccountStatus.PENDING) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account is waiting for approval by your society admin");
        }
        if (u.getStatus() == AccountStatus.DISABLED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account has been disabled by your society admin");
        }
        if (u.getStatus() == AccountStatus.UNVERIFIED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Please confirm your email first.", "EMAIL_NOT_VERIFIED");
        }
        if (u.isMustChangePassword()) {
            // Enforced here, not just in the app: a temporary password from an email opens nothing but this step.
            throw new ApiException(HttpStatus.FORBIDDEN, "Please set your own password first.", "PASSWORD_CHANGE_REQUIRED");
        }
        return u;
    }

    /** The logged-in user whatever their status (so a pending resident can see that they are pending). */
    public User getAny() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (!(principal instanceof Jwt jwt)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        return users.findWithSocietyById(Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
    }
}
