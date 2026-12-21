package com.example.shipyard.api.dto;

import com.example.shipyard.domain.entity.Deployment;
import com.example.shipyard.domain.enums.DeploymentStatus;

import java.time.Instant;
import java.util.UUID;

public record DeploymentResponse(
        UUID id,
        UUID projectId,
        DeploymentStatus status,
        String imageTag,
        String containerId,
        String errorMessage,
        Instant startedAt,
        Instant finishedAt
) {
    public static DeploymentResponse from(Deployment d) {
        return new DeploymentResponse(
                d.getId(),
                d.getProject().getId(),
                d.getStatus(),
                d.getImageTag(),
                d.getContainerId(),
                d.getErrorMessage(),
                d.getStartedAt(),
                d.getFinishedAt()
        );
    }
}
