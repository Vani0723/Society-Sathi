package com.societystaff.web;

import com.societystaff.dto.Dtos.EngagementDto;
import com.societystaff.dto.Dtos.EngagementRequest;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.EngagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/engagements")
@RequiredArgsConstructor
public class EngagementController {

    private final EngagementService engagements;
    private final CurrentUser currentUser;

    @PostMapping
    @PreAuthorize("hasRole('RESIDENT')")
    public EngagementDto request(@Valid @RequestBody EngagementRequest req) {
        return engagements.request(currentUser.get(), req);
    }

    @GetMapping("/mine")
    public List<EngagementDto> mine() {
        return engagements.mine(currentUser.get());
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('STAFF')")
    public EngagementDto accept(@PathVariable Long id) {
        return engagements.respond(currentUser.get(), id, true);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('STAFF')")
    public EngagementDto reject(@PathVariable Long id) {
        return engagements.respond(currentUser.get(), id, false);
    }

    @PostMapping("/{id}/end")
    public EngagementDto end(@PathVariable Long id) {
        return engagements.end(currentUser.get(), id);
    }
}
