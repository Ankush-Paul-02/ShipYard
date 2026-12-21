package com.example.shipyard.core.port;

import java.util.UUID;

public interface LogPublisher {
    void publish(UUID deploymentId, String line);
}
