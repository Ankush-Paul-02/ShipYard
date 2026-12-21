package com.example.shipyard.domain.entity;

import com.example.shipyard.domain.enums.RuntimeType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "projects")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 63)
    private String subdomain;

    @Column(name = "repo_url", nullable = false)
    private String repoUrl;

    @Column(nullable = false, length = 100)
    @Builder.Default
    private String branch = "main";

    @Enumerated(EnumType.STRING)
    @Column(name = "runtime_type", nullable = false, length = 30)
    private RuntimeType runtimeType;

    @Column(name = "container_port", nullable = false)
    @Builder.Default
    private int containerPort = 3000;

    @Column(name = "active_container_id", length = 128)
    private String activeContainerId;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
