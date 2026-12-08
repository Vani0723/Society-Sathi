package com.societystaff.web;

import com.societystaff.dto.Dtos.PushSubscribeRequest;
import com.societystaff.dto.Dtos.PushUnsubscribeRequest;
import com.societystaff.push.WebPushService;
import com.societystaff.service.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    private final WebPushService push;
    private final CurrentUser currentUser;

    /** The server's VAPID public key, needed by the browser to subscribe. */
    @GetMapping("/public-key")
    public Map<String, String> publicKey() {
        return Map.of("publicKey", push.publicKey());
    }

    @PostMapping("/subscribe")
    public void subscribe(@Valid @RequestBody PushSubscribeRequest req) {
        push.subscribe(currentUser.get(), req);
    }

    /** Called on logout so the device stops receiving this user's alerts. */
    @PostMapping("/unsubscribe")
    public void unsubscribe(@Valid @RequestBody PushUnsubscribeRequest req) {
        push.unsubscribe(req.endpoint());
    }
}
