package com.example.shipyard.core.strategy;

import com.example.shipyard.domain.enums.RuntimeType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class JavaMavenBuildStrategy implements BuildStrategy {

    @Override
    public RuntimeType supportedRuntime() {
        return RuntimeType.JAVA_MAVEN;
    }

    @Override
    public void prepareBuildContext(Path repoDir, int containerPort) {
        Path dockerfile = repoDir.resolve("Dockerfile");
        if (Files.exists(dockerfile)) {
            return;
        }
        String content = """
                FROM maven:3.9-eclipse-temurin-21 AS build
                WORKDIR /app
                COPY pom.xml .
                COPY src ./src
                RUN mvn -q -DskipTests package
                
                FROM eclipse-temurin:21-jre-alpine
                WORKDIR /app
                COPY --from=build /app/target/*.jar app.jar
                EXPOSE %d
                ENTRYPOINT ["java", "-jar", "app.jar"]
                """.formatted(containerPort);
        try {
            Files.writeString(dockerfile, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate Java Maven Dockerfile", e);
        }
    }
}
