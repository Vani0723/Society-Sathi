package com.societystaff.web;

import com.societystaff.dto.Dtos.NotificationList;
import com.societystaff.service.CurrentUser;
import com.societystaff.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notifications;
    private final CurrentUser currentUser;

    @GetMapping
    public NotificationList list() {
        return notifications.list(currentUser.get());
    }

    @PostMapping("/read-all")
    public void readAll() {
        notifications.markAllSeen(currentUser.get());
    }
}
