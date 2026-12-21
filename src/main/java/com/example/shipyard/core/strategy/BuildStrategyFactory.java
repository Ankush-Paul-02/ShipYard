package com.example.shipyard.core.strategy;

import com.example.shipyard.domain.enums.RuntimeType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class BuildStrategyFactory {

    private final Map<RuntimeType, BuildStrategy> strategies = new EnumMap<>(RuntimeType.class);

    public BuildStrategyFactory(List<BuildStrategy> strategyList) {
        for (BuildStrategy strategy : strategyList) {
            strategies.put(strategy.supportedRuntime(), strategy);
        }
    }

    public BuildStrategy getStrategy(RuntimeType runtimeType) {
        BuildStrategy strategy = strategies.get(runtimeType);
        if (strategy == null) {
            throw new IllegalArgumentException("No BuildStrategy registered for runtime: " + runtimeType);
        }
        return strategy;
    }
}