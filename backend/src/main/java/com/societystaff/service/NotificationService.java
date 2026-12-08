package com.societystaff.service;

import com.societystaff.dto.Dtos.NotificationList;
import com.societystaff.model.Notification;
import com.societystaff.model.Role;
import com.societystaff.model.User;
import com.societystaff.push.WebPushService;
import com.societystaff.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * In-app notifications. The frontend polls these; SMS / WhatsApp / push can be plugged in here later.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notifications;
    private final DtoMapper mapper;
    private final LiveEventService live;
    private final WebPushService push;

    @Transactional
    public void notify(User user, String message) {
        notify(user, message, homeFor(user.getRole()));
    }

    /** @param url the screen that tapping the push notification opens */
    @Transactional
    public void notify(User user, String message, String url) {
        Notification n = notifications.save(new Notification(user, message));
        live.send(user.getId(), "notification", mapper.notification(n));
        push.send(user.getId(), "SocietySathi", message, url, "n" + n.getId());
    }

    /** Where tapping a push notification should open the app. */
    private static String homeFor(Role role) {
        return switch (role) {
            case RESIDENT -> "/home";
            case STAFF -> "/work";
            case ADMIN -> "/admin";
            default -> "/notifications";
        };
    }

    @Transactional(readOnly = true)
    public NotificationList list(User user) {
        return new NotificationList(notifications.countByUserAndSeenFalse(user),
                notifications.findTop50ByUserOrderByCreatedAtDesc(user).stream().map(mapper::notification).toList());
    }

    @Transactional
    public void markAllSeen(User user) {
        notifications.markAllSeen(user);
    }
}
