package com.example.shipyard.infrastructure.redis;

import com.example.shipyard.core.port.LogPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RedisLogPublisher implements LogPublisher {

    public static final String LOG_CHANNEL_PREFIX = "shipyard:logs:";
    private final StringRedisTemplate redisTemplate;

    @Override
    public void publish(UUID deploymentId, String line) {
        if (line != null && !line.isBlank()) {
            redisTemplate.convertAndSend(LOG_CHANNEL_PREFIX + deploymentId, line.stripTrailing());
        }
    }
}
