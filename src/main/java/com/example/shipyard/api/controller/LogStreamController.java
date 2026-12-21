package com.example.shipyard.api.controller;

import com.example.shipyard.infrastructure.redis.RedisLogPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/deployments")
@RequiredArgsConstructor
public class LogStreamController {

    private final RedisMessageListenerContainer listenerContainer;

    @GetMapping(value = "/{deploymentId}/logs", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamLogs(@PathVariable UUID deploymentId) {
        SseEmitter emitter = new SseEmitter(10 * 60 * 1000L); // 10 min timeout
        ChannelTopic topic = new ChannelTopic(RedisLogPublisher.LOG_CHANNEL_PREFIX + deploymentId);

        MessageListener listener = (message, pattern) -> {
            String line = new String(message.getBody(), StandardCharsets.UTF_8);
            try {
                emitter.send(SseEmitter.event().name("log").data(line));
                if (line.startsWith("[SHIPYARD] Deployment LIVE") || line.startsWith("[SHIPYARD] FAILED:")) {
                    emitter.complete();
                }
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        };

        listenerContainer.addMessageListener(listener, topic);

        Runnable cleanup = () -> listenerContainer.removeMessageListener(listener, topic);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ignored -> cleanup.run());

        return emitter;
    }
}