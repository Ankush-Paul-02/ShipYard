package com.example.shipyard.repository;

import com.example.shipyard.domain.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    boolean existsBySubdomain(String subdomain);

    Optional<Project> findBySubdomain(String subdomain);

    List<Project> findByRepoUrlIgnoreCaseAndBranch(String repoUrl, String branch);
}
