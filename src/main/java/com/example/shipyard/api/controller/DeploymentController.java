package com.example.shipyard.api.controller;

import com.example.shipyard.api.dto.DeploymentResponse;
import com.example.shipyard.core.facade.DeploymentFacade;
import com.example.shipyard.domain.entity.Deployment;
import com.example.shipyard.domain.entity.Project;
import com.example.shipyard.repository.DeploymentRepository;
import com.example.shipyard.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DeploymentController {

    private final ProjectRepository projectRepository;
    private final DeploymentRepository deploymentRepository;
    private final DeploymentFacade deploymentFacade;

    @PostMapping("/projects/{projectId}/deploy")
    public ResponseEntity<DeploymentResponse> triggerDeployment(@PathVariable UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new IllegalArgumentException("Project not found: " + projectId));

        Deployment deployment = Deployment.builder()
                .project(project)
                .build();
        Deployment saved = deploymentRepository.save(deployment);

        // Run asynchronously on a lightweight Java 21 Virtual Thread
        Thread.ofVirtual().name("deploy-" + saved.getId()).start(() ->
                deploymentFacade.executeDeployment(saved.getId())
        );

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(DeploymentResponse.from(saved));
    }

    @GetMapping("/projects/{projectId}/deployments")
    public List<DeploymentResponse> listProjectDeployments(@PathVariable UUID projectId) {
        return deploymentRepository.findByProjectIdOrderByStartedAtDesc(projectId).stream()
                .map(DeploymentResponse::from)
                .toList();
    }

    @GetMapping("/deployments/{deploymentId}")
    public DeploymentResponse getDeployment(@PathVariable UUID deploymentId) {
        Deployment deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new IllegalArgumentException("Deployment not found: " + deploymentId));
        return DeploymentResponse.from(deployment);
    }
}
