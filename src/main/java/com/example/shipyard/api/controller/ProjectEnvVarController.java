package com.example.shipyard.api.controller;

import com.example.shipyard.core.exception.ResourceNotFoundException;
import com.example.shipyard.domain.entity.Project;
import com.example.shipyard.domain.entity.ProjectEnvVar;
import com.example.shipyard.infrastructure.security.AesGcmEncryptor;
import com.example.shipyard.repository.ProjectEnvVarRepository;
import com.example.shipyard.repository.ProjectRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/env")
@RequiredArgsConstructor
public class ProjectEnvVarController {

    private final ProjectRepository projectRepository;
    private final ProjectEnvVarRepository envVarRepository;
    private final AesGcmEncryptor encryptor;

    @PutMapping
    @Transactional
    public ResponseEntity<EnvVarSummary> upsertEnvVar(
            @PathVariable UUID projectId,
            @Valid @RequestBody EnvVarRequest request
    ) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        String encrypted = encryptor.encrypt(request.value());

        ProjectEnvVar envVar = envVarRepository.findByProjectIdAndEnvKey(projectId, request.key())
                .map(existing -> {
                    existing.setEncryptedValue(encrypted);
                    return existing;
                })
                .orElseGet(() -> ProjectEnvVar.builder()
                        .project(project)
                        .envKey(request.key())
                        .encryptedValue(encrypted)
                        .build());

        ProjectEnvVar saved = envVarRepository.save(envVar);
        return ResponseEntity.ok(new EnvVarSummary(saved.getId(), saved.getEnvKey(), saved.getCreatedAt()));
    }

    @GetMapping
    public List<EnvVarSummary> listEnvVars(@PathVariable UUID projectId) {
        return envVarRepository.findByProjectId(projectId).stream()
                .map(e -> new EnvVarSummary(e.getId(), e.getEnvKey(), e.getCreatedAt()))
                .toList();
    }

    @DeleteMapping("/{key}")
    @Transactional
    public ResponseEntity<Void> deleteEnvVar(@PathVariable UUID projectId, @PathVariable String key) {
        envVarRepository.deleteByProjectIdAndEnvKey(projectId, key);
        return ResponseEntity.noContent().build();
    }

    public record EnvVarRequest(
            @NotBlank @Pattern(regexp = "^[A-Z_][A-Z0-9_]*$", message = "Key must be UPPER_SNAKE_CASE") String key,
            @NotBlank String value
    ) {
    }

    public record EnvVarSummary(UUID id, String key, Instant createdAt) {
    }
}