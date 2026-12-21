package com.example.shipyard.domain.enums;

import java.util.Set;

public enum DeploymentStatus {
    QUEUED,
    CLONING,
    BUILDING,
    DEPLOYING,
    LIVE,
    FAILED;

    public boolean canTransitionTo(DeploymentStatus target) {
        return switch (this) {
            case QUEUED -> Set.of(CLONING, FAILED).contains(target);
            case CLONING -> Set.of(BUILDING, FAILED).contains(target);
            case BUILDING -> Set.of(DEPLOYING, FAILED).contains(target);
            case DEPLOYING -> Set.of(LIVE, FAILED).contains(target);
            case LIVE, FAILED -> false;
        };
    }
}
