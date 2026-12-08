package com.societystaff.web;

import com.societystaff.dto.Dtos.*;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.GateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/gate")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SECURITY')")
public class GateController {

    private final GateService gate;
    private final CurrentUser currentUser;

    @GetMapping("/staff")
    public List<StaffDto> search(@RequestParam String q) {
        return gate.searchStaff(q);
    }

    @PostMapping("/entry")
    public GateLogDto entry(@Valid @RequestBody GateEntryRequest req) {
        return gate.entry(currentUser.get(), req);
    }

    @PostMapping("/scan")
    public ScanResult scan(@Valid @RequestBody ScanRequest req) {
        return gate.scan(currentUser.get(), req);
    }

    @PostMapping("/{id}/exit")
    public GateLogDto exit(@PathVariable Long id) {
        return gate.exit(currentUser.get(), id);
    }

    // The society admin can also view who is inside and the register.
    @GetMapping("/inside")
    @PreAuthorize("hasAnyRole('SECURITY', 'ADMIN')")
    public List<GateLogDto> inside() {
        return gate.inside(currentUser.get());
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyRole('SECURITY', 'ADMIN')")
    public List<GateLogDto> logs(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return gate.logs(currentUser.get(), date);
    }
}
