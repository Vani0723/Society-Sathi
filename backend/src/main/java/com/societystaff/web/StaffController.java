package com.societystaff.web;

import com.societystaff.dto.Dtos.*;
import com.societystaff.model.StaffCategory;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.StaffService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staff;
    private final CurrentUser currentUser;

    @GetMapping
    public List<StaffDto> search(@RequestParam(required = false) StaffCategory category,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @RequestParam(defaultValue = "false") boolean onlyAvailable) {
        return staff.search(currentUser.get(), category, date, onlyAvailable);
    }

    @GetMapping("/lookup")
    @PreAuthorize("hasRole('RESIDENT')")
    public StaffDto lookup(@RequestParam String phone) {
        return staff.lookupByPhone(phone);
    }

    @GetMapping("/{id:\\d+}")
    public StaffDto get(@PathVariable Long id) {
        return staff.get(id);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('STAFF')")
    public StaffDto me() {
        return staff.myProfile(currentUser.get());
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('STAFF')")
    public StaffDto update(@Valid @RequestBody StaffProfileUpdate req) {
        return staff.updateProfile(currentUser.get(), req);
    }

    @GetMapping("/me/leaves")
    @PreAuthorize("hasRole('STAFF')")
    public List<LeaveDto> leaves() {
        return staff.myLeaves(currentUser.get());
    }

    @PostMapping("/me/leaves")
    @PreAuthorize("hasRole('STAFF')")
    public LeaveDto addLeave(@Valid @RequestBody LeaveRequest req) {
        return staff.addLeave(currentUser.get(), req);
    }

    @DeleteMapping("/me/leaves/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public void deleteLeave(@PathVariable Long id) {
        staff.deleteLeave(currentUser.get(), id);
    }

    /** A fresh single-use QR pass to show the guard at the gate. */
    @PostMapping("/me/gate-pass")
    @PreAuthorize("hasRole('STAFF')")
    public GatePassDto gatePass() {
        return staff.gatePass(currentUser.get());
    }

    @GetMapping("/me/attendance")
    @PreAuthorize("hasRole('STAFF')")
    public List<GateLogDto> attendance() {
        return staff.myAttendance(currentUser.get());
    }
}
