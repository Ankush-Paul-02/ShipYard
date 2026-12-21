package com.example.shipyard.api.dto;

import com.example.shipyard.domain.entity.Project;
import com.example.shipyard.domain.enums.RuntimeType;

import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        String name,
        String subdomain,
        String liveUrl,
        String repoUrl,
        String branch,
        RuntimeType runtimeType,
        int containerPort,
        String activeContainerId,
        Instant createdAt
) {
    public static ProjectResponse from(Project project, String baseDomain) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getSubdomain(),
                "http://" + project.getSubdomain() + "." + baseDomain,
                project.getRepoUrl(),
                project.getBranch(),
                project.getRuntimeType(),
                project.getContainerPort(),
                project.getActiveContainerId(),
                project.getCreatedAt()
        );
    }
}