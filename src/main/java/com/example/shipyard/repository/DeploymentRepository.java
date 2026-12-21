package com.example.shipyard.repository;

import com.example.shipyard.domain.entity.Deployment;
import io.lettuce.core.dynamic.annotation.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeploymentRepository extends JpaRepository<Deployment, UUID> {
    List<Deployment> findByProjectIdOrderByStartedAtDesc(UUID projectId);

    @Query("SELECT d FROM Deployment d JOIN FETCH d.project WHERE d.id = :id")
    Optional<Deployment> findByIdWithProject(@Param("id") UUID id);
}
