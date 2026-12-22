package com.example.shipyard.core.facade;

import com.example.shipyard.core.health.HttpHealthChecker;
import com.example.shipyard.core.port.ContainerRuntime;
import com.example.shipyard.core.port.GitCloner;
import com.example.shipyard.core.port.LogPublisher;
import com.example.shipyard.core.strategy.BuildStrategyFactory;
import com.example.shipyard.domain.entity.Deployment;
import com.example.shipyard.domain.entity.Project;
import com.example.shipyard.domain.enums.DeploymentStatus;
import com.example.shipyard.infrastructure.security.AesGcmEncryptor;
import com.example.shipyard.repository.DeploymentRepository;
import com.example.shipyard.repository.ProjectEnvVarRepository;
import com.example.shipyard.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeploymentFacade {

    private final ProjectRepository projectRepository;
    private final DeploymentRepository deploymentRepository;
    private final GitCloner gitCloner;
    private final BuildStrategyFactory buildStrategyFactory;
    private final ContainerRuntime containerRuntime;
    private final LogPublisher logPublisher;
    private final HttpHealthChecker healthChecker;
    private final ProjectEnvVarRepository envVarRepository;
    private final AesGcmEncryptor encryptor;

    @Value("${shipyard.docker.workspace-dir}")
    private String workspaceDir;

    @Value("${shipyard.docker.network:shipyard-net}")
    private String dockerNetwork;

    public void executeDeployment(UUID deploymentId) {
        Deployment deployment = deploymentRepository.findByIdWithProject(deploymentId)
                .orElseThrow(() -> new IllegalArgumentException("Deployment not found: " + deploymentId));
        Project project = deployment.getProject();
        Path buildDir = Path.of(workspaceDir, deploymentId.toString());

        try {
            // 1. Clone Repo
            updateStatus(deployment, DeploymentStatus.CLONING);
            logPublisher.publish(deploymentId, "[SHIPYARD] Cloning " + project.getRepoUrl());
            Files.createDirectories(buildDir);
            gitCloner.cloneRepository(project.getRepoUrl(), project.getBranch(), buildDir);

            // 2. Prepare Dockerfile via Strategy Pattern
            var strategy = buildStrategyFactory.getStrategy(project.getRuntimeType());
            strategy.prepareBuildContext(buildDir, project.getContainerPort());

            // 3. Build Docker Image
            updateStatus(deployment, DeploymentStatus.BUILDING);
            String imageTag = "shipyard/%s:%s".formatted(project.getSubdomain(), deploymentId.toString().substring(0, 8));
            deployment.setImageTag(imageTag);
            deploymentRepository.save(deployment);

            containerRuntime.buildImage(buildDir, imageTag, deploymentId);

            // 4. Deploy & Verify Health Before Swapping
            updateStatus(deployment, DeploymentStatus.DEPLOYING);
            String oldContainerId = project.getActiveContainerId();
            String containerName = "shipyard-%s-%s".formatted(project.getSubdomain(), deploymentId.toString().substring(0, 8));

            Map<String, String> decryptedEnv = new LinkedHashMap<>();
            envVarRepository.findByProjectId(project.getId())
                    .forEach(ev -> decryptedEnv.put(ev.getEnvKey(), encryptor.decrypt(ev.getEncryptedValue())));

            if (!decryptedEnv.isEmpty()) {
                logPublisher.publish(deploymentId, "[SHIPYARD] Injecting " + decryptedEnv.size() + " encrypted environment variable(s)");
            }

            String newContainerId = containerRuntime.runContainer(
                    imageTag,
                    containerName,
                    project.getSubdomain(),
                    project.getContainerPort(),
                    dockerNetwork,
                    decryptedEnv
            );
            deployment.setContainerId(newContainerId);
            deploymentRepository.save(deployment);

            // Wait for Traefik + new container to respond with 2xx/3xx
            boolean healthy = healthChecker.waitUntilHealthy(deploymentId, project.getSubdomain(), "/");
            if (!healthy) {
                logPublisher.publish(deploymentId, "[SHIPYARD] Health check failed! Rolling back new container: " + newContainerId);
                containerRuntime.stopAndRemoveContainer(newContainerId);
                if (oldContainerId != null) {
                    logPublisher.publish(deploymentId, "[SHIPYARD] Previous container kept LIVE: " + oldContainerId);
                }
                throw new IllegalStateException("Health check failed for " + project.getSubdomain() + ".localhost");
            }

            // 5. Commit Swap, Mark Live & Clean up old container
            project.setActiveContainerId(newContainerId);
            projectRepository.save(project);

            updateStatus(deployment, DeploymentStatus.LIVE);
            logPublisher.publish(deploymentId, "[SHIPYARD] Deployment LIVE at http://" + project.getSubdomain() + ".localhost");

            if (oldContainerId != null && !oldContainerId.equals(newContainerId)) {
                logPublisher.publish(deploymentId, "[SHIPYARD] Stopping previous container: " + oldContainerId);
                containerRuntime.stopAndRemoveContainer(oldContainerId);
            }
        } catch (Throwable t) {
            String message = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
            log.error("Deployment {} failed", deploymentId, t);

            // Update DB state to FAILED safely
            try {
                markFailed(deploymentId, message);
            } catch (Exception dbEx) {
                log.error("Failed to persist FAILED status for deployment {}", deploymentId, dbEx);
            }

            // Notify live/replaying SSE clients
            logPublisher.publish(deploymentId, "[SHIPYARD] Deployment FAILED: " + message);
        } finally {
            cleanupDirectory(buildDir);
        }
    }

    private void updateStatus(Deployment deployment, DeploymentStatus status) {
        deployment.transitionTo(status);
        deploymentRepository.save(deployment);
    }

    private void cleanupDirectory(Path dir) {
        if (!Files.exists(dir)) return;
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException e) {
            log.warn("Failed to clean up temp directory {}: {}", dir, e.getMessage());
        }
    }

    private void markFailed(UUID deploymentId, String errorMessage) {
        deploymentRepository.findById(deploymentId).ifPresent(d -> {
            if (d.getStatus() != DeploymentStatus.LIVE && d.getStatus() != DeploymentStatus.FAILED) {
                d.setErrorMessage(errorMessage);
                d.transitionTo(DeploymentStatus.FAILED);
                deploymentRepository.save(d);
            }
        });
    }
}