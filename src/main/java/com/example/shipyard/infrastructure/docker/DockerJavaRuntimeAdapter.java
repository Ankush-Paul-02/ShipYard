package com.example.shipyard.infrastructure.docker;

import com.example.shipyard.core.port.ContainerRuntime;
import com.example.shipyard.core.port.LogPublisher;
import com.example.shipyard.domain.exception.DeploymentException;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.BuildImageResultCallback;
import com.github.dockerjava.api.model.BuildResponseItem;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.HostConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class DockerJavaRuntimeAdapter implements ContainerRuntime {

    private static final long MEMORY_LIMIT_BYTES = 256L * 1024 * 1024; // 256 MB
    private static final long NANO_CPUS_LIMIT = 500_000_000L;          // 0.5 vCPU

    private final DockerClient dockerClient;
    private final LogPublisher logPublisher;

    @Value("${shipyard.docker.base-domain:localhost}")
    private String baseDomain;

    @Override
    public String buildImage(Path buildContext, String imageTag, UUID deploymentId) {
        try {
            logPublisher.publish(deploymentId, "[SHIPYARD] Starting Docker image build: " + imageTag);

            BuildImageResultCallback callback = new BuildImageResultCallback() {
                @Override
                public void onNext(BuildResponseItem item) {
                    if (item.getStream() != null) {
                        logPublisher.publish(deploymentId, item.getStream());
                    }
                    if (item.getErrorDetail() != null) {
                        logPublisher.publish(deploymentId, "[ERROR] " + item.getErrorDetail().getMessage());
                    }
                    super.onNext(item);
                }
            };

            String imageId = dockerClient.buildImageCmd(buildContext.toFile())
                    .withTags(Set.of(imageTag))
                    .exec(callback)
                    .awaitImageId();

            logPublisher.publish(deploymentId, "[SHIPYARD] Build complete. Image ID: " + imageId);
            return imageId;
        } catch (Exception e) {
            throw new DeploymentException("Docker build failed for " + imageTag, e);
        }
    }

    @Override
    public String runContainer(String imageTag, String containerName, String subdomain, int containerPort, String network, Map<String, String> decryptedEnv) {
        try {
            String hostRule = "Host(`%s.%s`)".formatted(subdomain, baseDomain);
            String routerKey = "shipyard-" + subdomain;

            Map<String, String> labels = Map.of(
                    "traefik.enable", "true",
                    "traefik.http.routers." + routerKey + ".rule", hostRule,
                    "traefik.http.routers." + routerKey + ".entrypoints", "web",
                    "traefik.http.services." + routerKey + ".loadbalancer.server.port", String.valueOf(containerPort),
                    "traefik.docker.network", network
            );

            HostConfig hostConfig = HostConfig.newHostConfig()
                    .withNetworkMode(network)
                    .withMemory(MEMORY_LIMIT_BYTES)
                    .withNanoCPUs(NANO_CPUS_LIMIT)
                    .withRestartPolicy(com.github.dockerjava.api.model.RestartPolicy.onFailureRestart(3));

            List<String> envList = (decryptedEnv == null || decryptedEnv.isEmpty())
                    ? List.of()
                    : decryptedEnv.entrySet().stream()
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .toList();

            var container = dockerClient.createContainerCmd(imageTag)
                    .withName(containerName)
                    .withEnv(envList)
                    .withExposedPorts(ExposedPort.tcp(containerPort))
                    .withHostConfig(hostConfig)
                    .withLabels(labels)
                    .exec();

            dockerClient.startContainerCmd(container.getId()).exec();
            log.info("Started container {} ({}) routed via {}", containerName, container.getId(), hostRule);
            return container.getId();
        } catch (Exception e) {
            throw new DeploymentException("Failed to start container " + containerName, e);
        }
    }

    @Override
    public void stopAndRemoveContainer(String containerId) {
        if (containerId == null || containerId.isBlank()) {
            return;
        }
        try {
            dockerClient.stopContainerCmd(containerId).withTimeout(5).exec();
        } catch (Exception e) {
            log.warn("Could not stop container {} (may already be stopped): {}", containerId, e.getMessage());
        }
        try {
            dockerClient.removeContainerCmd(containerId).withForce(true).exec();
            log.info("Removed old container {}", containerId);
        } catch (Exception e) {
            log.warn("Could not remove container {}: {}", containerId, e.getMessage());
        }
    }
}