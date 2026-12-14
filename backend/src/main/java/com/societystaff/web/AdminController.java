package com.societystaff.web;

import com.societystaff.dto.Dtos.*;
import com.societystaff.model.AccountStatus;
import com.societystaff.service.AdminService;
import com.societystaff.service.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService admin;
    private final CurrentUser currentUser;

    @GetMapping("/summary")
    public AdminSummary summary() {
        return admin.summary(currentUser.get());
    }

    @GetMapping("/residents")
    public List<UserDto> residents(@RequestParam(required = false) AccountStatus status) {
        return admin.residents(currentUser.get(), status);
    }

    @PostMapping("/residents")
    public ResidentCredentials createResident(@Valid @RequestBody CreateResidentRequest req) {
        return admin.createResident(currentUser.get(), req);
    }

    @PostMapping("/users/{id}/reset-password")
    public ResidentCredentials resetPassword(@PathVariable Long id) {
        return admin.resetPassword(currentUser.get(), id);
    }

    @PostMapping("/residents/{id}/approve")
    public UserDto approve(@PathVariable Long id) {
        return admin.approve(currentUser.get(), id);
    }

    @GetMapping("/guards")
    public List<UserDto> guards() {
        return admin.guards(currentUser.get());
    }

    @PostMapping("/guards")
    public UserDto createGuard(@Valid @RequestBody CreateGuardRequest req) {
        return admin.createGuard(currentUser.get(), req);
    }

    @PostMapping("/users/{id}/disable")
    public UserDto disable(@PathVariable Long id) {
        return admin.setEnabled(currentUser.get(), id, false);
    }

    @PostMapping("/users/{id}/enable")
    public UserDto enable(@PathVariable Long id) {
        return admin.setEnabled(currentUser.get(), id, true);
    }

    @GetMapping("/staff")
    public List<StaffDto> staff() {
        return admin.staff(currentUser.get());
    }

    @PostMapping("/staff/{id}/verify")
    public StaffDto verify(@PathVariable Long id) {
        return admin.setVerified(currentUser.get(), id, true);
    }

    @PostMapping("/staff/{id}/unverify")
    public StaffDto unverify(@PathVariable Long id) {
        return admin.setVerified(currentUser.get(), id, false);
    }
}
