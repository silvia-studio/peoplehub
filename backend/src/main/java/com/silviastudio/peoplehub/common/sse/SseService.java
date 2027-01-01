package com.silviastudio.peoplehub.common.sse;

import com.silviastudio.peoplehub.common.util.JsonUtil;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通用 SSE 实时推送服务（支持同一用户多标签页连接）。
 * - 推送时做快照遍历，避免并发 remove 导致迭代异常。
 * - 移除时用 computeIfPresent 保证原子性。
 */
@Service
public class SseService {

    private static final long SSE_TIMEOUT_MS = 30 * 60 * 1000L;

    private final ConcurrentHashMap<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long userId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Set<SseEmitter> set = Collections.newSetFromMap(new ConcurrentHashMap<>());
        Set<SseEmitter> existing = emitters.putIfAbsent(userId, set);
        (existing != null ? existing : set).add(emitter);

        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(() -> remove(userId, emitter));
        emitter.onError(e -> remove(userId, emitter));

        try {
            emitter.send(SseEmitter.event().name("connected").data("OK"));
        } catch (IOException e) {
            remove(userId, emitter);
        }
        return emitter;
    }

    public void emit(Long userId, String eventName, Object payload) {
        if (userId == null) return;
        Set<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null || userEmitters.isEmpty()) return;

        String data = JsonUtil.toJson(payload);
        for (SseEmitter emitter : new ArrayList<>(userEmitters)) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (IOException e) {
                emitter.completeWithError(e);
                remove(userId, emitter);
            }
        }
    }

    private void remove(Long userId, SseEmitter emitter) {
        emitters.computeIfPresent(userId, (key, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
    }
}
