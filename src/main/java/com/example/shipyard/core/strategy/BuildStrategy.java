package com.example.shipyard.core.strategy;

import com.example.shipyard.domain.enums.RuntimeType;

import java.nio.file.Path;

public interface BuildStrategy {
    RuntimeType supportedRuntime();

    void prepareBuildContext(Path repoDir, int containerPort);
}
