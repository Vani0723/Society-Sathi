package com.societystaff.web;

import com.societystaff.dto.Dtos.GateLogDto;
import com.societystaff.dto.Dtos.MyStaffToday;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.ResidentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/resident")
@RequiredArgsConstructor
@PreAuthorize("hasRole('RESIDENT')")
public class ResidentController {

    private final ResidentService residents;
    private final CurrentUser currentUser;

    @GetMapping("/my-staff")
    public List<MyStaffToday> myStaff() {
        return residents.myStaffToday(currentUser.get());
    }

    @GetMapping("/my-staff/{staffId}/attendance")
    public List<GateLogDto> attendance(@PathVariable Long staffId, @RequestParam(defaultValue = "30") int days) {
        return residents.attendance(currentUser.get(), staffId, days);
    }
}
