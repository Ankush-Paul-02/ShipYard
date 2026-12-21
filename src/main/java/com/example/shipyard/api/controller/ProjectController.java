package com.example.shipyard.api.controller;

import com.example.shipyard.api.dto.CreateProjectRequest;
import com.example.shipyard.api.dto.ProjectResponse;
import com.example.shipyard.domain.entity.Project;
import com.example.shipyard.repository.ProjectRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectRepository projectRepository;

    @Value("${shipyard.docker.base-domain:localhost}")
    private String baseDomain;

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest req) {
        if (projectRepository.existsBySubdomain(req.subdomain())) {
            throw new IllegalArgumentException("Subdomain already taken: " + req.subdomain());
        }

        Project project = Project.builder()
                .name(req.name())
                .subdomain(req.subdomain())
                .repoUrl(req.repoUrl())
                .branch(req.resolvedBranch())
                .runtimeType(req.runtimeType())
                .containerPort(req.resolvedPort())
                .build();

        Project saved = projectRepository.save(project);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ProjectResponse.from(saved, baseDomain));
    }

    @GetMapping
    public List<ProjectResponse> listProjects() {
        return projectRepository.findAll().stream()
                .map(p -> ProjectResponse.from(p, baseDomain))
                .toList();
    }

    @GetMapping("/{id}")
    public ProjectResponse getProject(@PathVariable UUID id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found: " + id));
        return ProjectResponse.from(project, baseDomain);
    }
}