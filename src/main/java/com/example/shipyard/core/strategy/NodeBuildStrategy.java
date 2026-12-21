package com.example.shipyard.core.strategy;

import com.example.shipyard.domain.enums.RuntimeType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class NodeBuildStrategy implements BuildStrategy {

    @Override
    public RuntimeType supportedRuntime() {
        return RuntimeType.NODE_JS;
    }

    @Override
    public void prepareBuildContext(Path repoDir, int containerPort) {
        Path dockerfile = repoDir.resolve("Dockerfile");
        if (Files.exists(dockerfile)) {
            return; // Respect user-provided Dockerfile
        }
        String content = """
                FROM node:22-alpine
                WORKDIR /app
                COPY package*.json ./
                RUN npm ci --only=production
                COPY . .
                EXPOSE %d
                CMD ["npm", "start"]
                """.formatted(containerPort);
        try {
            Files.writeString(dockerfile, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate Node.js Dockerfile", e);
        }
    }
}