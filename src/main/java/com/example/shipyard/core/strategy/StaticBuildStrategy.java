package com.example.shipyard.core.strategy;

import com.example.shipyard.domain.enums.RuntimeType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class StaticBuildStrategy implements BuildStrategy {

    @Override
    public RuntimeType supportedRuntime() {
        return RuntimeType.STATIC_HTML;
    }

    @Override
    public void prepareBuildContext(Path repoDir, int containerPort) {
        Path dockerfile = repoDir.resolve("Dockerfile");
        if (Files.exists(dockerfile)) {
            return;
        }
        String content = """
                FROM nginx:alpine
                COPY . /usr/share/nginx/html
                EXPOSE 80
                CMD ["nginx", "-g", "daemon off;"]
                """;
        try {
            Files.writeString(dockerfile, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate Static Nginx Dockerfile", e);
        }
    }
}