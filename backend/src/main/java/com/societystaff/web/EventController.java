package com.societystaff.web;

import com.societystaff.service.CurrentUser;
import com.societystaff.service.LiveEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/**
 * Live event stream. Events:
 * <ul>
 *   <li>{@code notification}: a new alert for this user (payload: the notification)</li>
 *   <li>{@code gate}: someone entered/left this society's gate (sent to guards and admins, to refresh lists)</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final LiveEventService live;
    private final CurrentUser currentUser;

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return live.subscribe(currentUser.get().getId());
    }

    /**
     * A closed tab or a sleeping phone drops the stream; that is normal, not an error.
     * (Scoped to this controller so real I/O errors elsewhere are still reported.)
     */
    @ExceptionHandler({AsyncRequestNotUsableException.class, IOException.class})
    public void clientDisconnected() {
        // nothing to send: the client is gone and the emitter has already been removed
    }
}
