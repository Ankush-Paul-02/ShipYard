package com.example.shipyard.api.controller;

import com.example.shipyard.core.facade.DeploymentFacade;
import com.example.shipyard.domain.entity.Deployment;
import com.example.shipyard.domain.entity.Project;
import com.example.shipyard.domain.enums.DeploymentStatus;
import com.example.shipyard.infrastructure.security.GitHubWebhookSignatureVerifier;
import com.example.shipyard.repository.DeploymentRepository;
import com.example.shipyard.repository.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class GitHubWebhookController {

    private final GitHubWebhookSignatureVerifier signatureVerifier;
    private final ProjectRepository projectRepository;
    private final DeploymentRepository deploymentRepository;
    private final DeploymentFacade deploymentFacade;
    private final ObjectMapper objectMapper;

    @PostMapping("/github")
    public ResponseEntity<?> handleGitHubWebhook(
            @RequestHeader(value = "X-GitHub-Event", required = false) String event,
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody byte[] rawBody
    ) throws Exception {
        // 1. Verify HMAC-SHA256 signature
        if (!signatureVerifier.isValid(rawBody, signature)) {
            log.warn("Rejected GitHub webhook: invalid signature");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid webhook signature"));
        }

        // 2. Ignore non-push events (e.g., ping)
        if ("ping".equalsIgnoreCase(event)) {
            return ResponseEntity.ok(Map.of("status", "pong"));
        }
        if (!"push".equalsIgnoreCase(event)) {
            return ResponseEntity.ok(Map.of("status", "ignored", "event", String.valueOf(event)));
        }

        // 3. Extract repo URL & branch name from ref ("refs/heads/main" -> "main")
        JsonNode root = objectMapper.readTree(rawBody);
        String ref = root.path("ref").asText("");
        String branch = ref.startsWith("refs/heads/") ? ref.substring("refs/heads/".length()) : ref;
        String cloneUrl = root.path("repository").path("clone_url").asText("");

        if (branch.isBlank() || cloneUrl.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Missing ref or repository.clone_url"));
        }

        // 4. Find matching projects and trigger async deployments on Virtual Threads
        List<Project> matches = projectRepository.findByRepoUrlIgnoreCaseAndBranch(cloneUrl, branch);
        if (matches.isEmpty()) {
            log.info("No ShipYard project matched {} ({})", cloneUrl, branch);
            return ResponseEntity.ok(Map.of("status", "no_matching_project", "repoUrl", cloneUrl, "branch", branch));
        }

        List<String> triggeredIds = matches.stream().map(project -> {
            Deployment deployment = Deployment.builder()
                    .project(project)
                    .status(DeploymentStatus.QUEUED)
                    .build();
            Deployment saved = deploymentRepository.save(deployment);

            Thread.startVirtualThread(() -> deploymentFacade.executeDeployment(saved.getId()));
            log.info("Webhook triggered deployment {} for project {}", saved.getId(), project.getSubdomain());
            return saved.getId().toString();
        }).toList();

        return ResponseEntity.accepted().body(Map.of(
                "status", "triggered",
                "deploymentIds", triggeredIds
        ));
    }
}