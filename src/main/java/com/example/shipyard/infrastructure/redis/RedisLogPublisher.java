package com.example.shipyard.infrastructure.redis;

import com.example.shipyard.core.port.LogPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RedisLogPublisher implements LogPublisher {

    private static final String CHANNEL_PREFIX = "shipyard:channel:";
    private static final String HISTORY_PREFIX = "shipyard:logs:";
    private static final Duration LOG_TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;

    public static String channelFor(UUID deploymentId) {
        return CHANNEL_PREFIX + deploymentId;
    }

    @Override
    public void publish(UUID deploymentId, String line) {
        String historyKey = HISTORY_PREFIX + deploymentId;
        String channel = CHANNEL_PREFIX + deploymentId;

        // 1. Persist to Redis List for late-joining clients
        redisTemplate.opsForList().rightPush(historyKey, line);
        redisTemplate.expire(historyKey, LOG_TTL);

        // 2. Broadcast to live SSE subscribers
        redisTemplate.convertAndSend(channel, line);
    }

    @Override
    public List<String> getHistory(UUID deploymentId) {
        List<String> logs = redisTemplate.opsForList().range(HISTORY_PREFIX + deploymentId, 0, -1);
        return logs != null ? logs : Collections.emptyList();
    }
}
