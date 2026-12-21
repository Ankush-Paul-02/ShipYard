package com.example.shipyard.api.dto;

import com.example.shipyard.domain.enums.RuntimeType;
import jakarta.validation.constraints.*;

public record CreateProjectRequest(
        @NotBlank(message = "Project name is required")
        String name,

        @NotBlank(message = "Subdomain is required")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Subdomain must contain only lowercase letters, numbers, and hyphens")
        String subdomain,

        @NotBlank(message = "Repository URL is required")
        String repoUrl,

        String branch,

        @NotNull(message = "Runtime type is required")
        RuntimeType runtimeType,

        @Min(1) @Max(65535)
        Integer containerPort
) {
    public String resolvedBranch() {
        return (branch == null || branch.isBlank()) ? "main" : branch;
    }

    public int resolvedPort() {
        if (containerPort != null) return containerPort;
        return switch (runtimeType) {
            case STATIC_HTML -> 80;
            case JAVA_MAVEN -> 8080;
            case NODE_JS -> 3000;
        };
    }
}
