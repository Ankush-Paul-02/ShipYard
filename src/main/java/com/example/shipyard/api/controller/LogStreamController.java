package com.example.shipyard.api.controller;

import com.example.shipyard.core.port.LogPublisher;
import com.example.shipyard.domain.entity.Deployment;
import com.example.shipyard.domain.enums.DeploymentStatus;
import com.example.shipyard.infrastructure.redis.RedisLogPublisher;
import com.example.shipyard.repository.DeploymentRepository;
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
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/deployments")
@RequiredArgsConstructor
public class LogStreamController {

    private final DeploymentRepository deploymentRepository;
    private final LogPublisher logPublisher;
    private final RedisMessageListenerContainer listenerContainer;

    @GetMapping(value = "/{deploymentId}/logs", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamLogs(@PathVariable UUID deploymentId) {
        Deployment deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new IllegalArgumentException("Deployment not found: " + deploymentId));

        SseEmitter emitter = new SseEmitter(10 * 60 * 1000L); // 10 min timeout

        // 1. Replay buffered logs first
        List<String> history = logPublisher.getHistory(deploymentId);
        for (String line : history) {
            sendSafely(emitter, line);
        }

        // 2. If already finished, close the stream cleanly
        if (deployment.getStatus() == DeploymentStatus.LIVE
                || deployment.getStatus() == DeploymentStatus.FAILED) {
            emitter.complete();
            return emitter;
        }

        // 3. Otherwise, subscribe for remaining live logs
        ChannelTopic topic = new ChannelTopic(RedisLogPublisher.channelFor(deploymentId));
        MessageListener listener = (message, pattern) -> {
            String line = message.toString();
            sendSafely(emitter, line);

            if (line.contains("[SHIPYARD] Deployment LIVE") || line.contains("[SHIPYARD] Deployment FAILED")) {
                emitter.complete();
            }
        };

        listenerContainer.addMessageListener(listener, topic);

        Runnable cleanup = () -> listenerContainer.removeMessageListener(listener, topic);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        return emitter;
    }

    private void sendSafely(SseEmitter emitter, String line) {
        try {
            emitter.send(SseEmitter.event().name("log").data(line));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
    }
}