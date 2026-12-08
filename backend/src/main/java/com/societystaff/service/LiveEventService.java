package com.societystaff.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Pushes events to open browser tabs over Server-Sent Events (one user may have several tabs/devices).
 * Events are sent only after the current transaction commits, so a client that reloads on an event
 * always sees the new data.
 *
 * Connections live in memory: fine for one server. For several servers, fan out through Redis pub/sub.
 */
@Service
@Slf4j
public class LiveEventService {

    private static final long STREAM_TIMEOUT_MS = 30 * 60 * 1000L; // client reconnects after this

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long userId) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        List<SseEmitter> list = emitters.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);
        Runnable remove = () -> list.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        try {
            emitter.send(SseEmitter.event().name("hello").data("connected"));
        } catch (IOException e) {
            remove.run();
        }
        return emitter;
    }

    /** Sends {@code event} to every open connection of the user, after the surrounding transaction commits. */
    public void send(Long userId, String event, Object data) {
        afterCommit(() -> deliver(userId, event, data));
    }

    public void send(Collection<Long> userIds, String event, Object data) {
        afterCommit(() -> userIds.forEach(id -> deliver(id, event, data)));
    }

    /** Closes all streams of a user (e.g. when an admin disables the account). */
    public void disconnect(Long userId) {
        afterCommit(() -> {
            List<SseEmitter> list = emitters.remove(userId);
            if (list != null) {
                list.forEach(SseEmitter::complete);
            }
        });
    }

    /** Keeps idle connections open through proxies and detects dead clients. */
    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        emitters.forEach((userId, list) -> list.forEach(em -> {
            try {
                em.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                list.remove(em);
            }
        }));
        emitters.entrySet().removeIf(e -> e.getValue().isEmpty());
    }

    private void deliver(Long userId, String event, Object data) {
        List<SseEmitter> list = emitters.get(userId);
        if (list == null) {
            return;
        }
        for (SseEmitter em : list) {
            try {
                em.send(SseEmitter.event().name(event).data(data));
            } catch (IOException | IllegalStateException e) {
                list.remove(em);
                log.debug("Dropped dead SSE connection of user {}", userId);
            }
        }
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
