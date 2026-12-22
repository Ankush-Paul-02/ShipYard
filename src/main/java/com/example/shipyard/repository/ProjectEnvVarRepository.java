package com.example.shipyard.repository;

import com.example.shipyard.domain.entity.ProjectEnvVar;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectEnvVarRepository extends JpaRepository<ProjectEnvVar, UUID> {
    List<ProjectEnvVar> findByProjectId(UUID projectId);

    Optional<ProjectEnvVar> findByProjectIdAndEnvKey(UUID projectId, String envKey);

    void deleteByProjectIdAndEnvKey(UUID projectId, String envKey);
}