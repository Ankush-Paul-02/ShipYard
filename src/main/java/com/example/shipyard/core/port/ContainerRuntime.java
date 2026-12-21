package com.example.shipyard.core.port;

import java.nio.file.Path;
import java.util.UUID;

public interface ContainerRuntime {
    String buildImage(Path buildContext, String imageTag, UUID deploymentId);

    String runContainer(String imageTag, String containerName, String subdomain, int containerPort, String network);

    void stopAndRemoveContainer(String containerId);
}
