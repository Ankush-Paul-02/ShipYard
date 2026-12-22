package com.example.shipyard.core.port;

import java.util.List;
import java.util.UUID;

public interface LogPublisher {
    void publish(UUID deploymentId, String line);

    List<String> getHistory(UUID deploymentId);
}
