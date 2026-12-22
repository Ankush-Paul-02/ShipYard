package com.example.shipyard.domain.entity;

import com.example.shipyard.domain.enums.DeploymentStatus;
import com.example.shipyard.domain.exception.InvalidStateTransitionException;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "deployments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Deployment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private DeploymentStatus status = DeploymentStatus.QUEUED;

    @Setter
    @Column(name = "image_tag", length = 150)
    private String imageTag;

    @Setter
    @Column(name = "container_id", length = 128)
    private String containerId;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "started_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant startedAt = Instant.now();

    @Column(name = "finished_at")
    private Instant finishedAt;

    public void transitionTo(DeploymentStatus nextStatus) {
        if (!this.status.canTransitionTo(nextStatus)) {
            throw new InvalidStateTransitionException(
                    "Cannot transition deployment %s from %s to %s".formatted(id, status, nextStatus)
            );
        }
        this.status = nextStatus;
        if (nextStatus == DeploymentStatus.LIVE || nextStatus == DeploymentStatus.FAILED) {
            this.finishedAt = Instant.now();
        }
    }

    public void fail(String reason) {
        this.errorMessage = reason;
        transitionTo(DeploymentStatus.FAILED);
    }
}
