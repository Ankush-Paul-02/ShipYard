package com.example.shipyard.infrastructure.git;

import com.example.shipyard.core.port.GitCloner;
import com.example.shipyard.domain.exception.DeploymentException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Slf4j
@Component
public class JGitClonerAdapter implements GitCloner {

    @Override
    public Path cloneRepository(String repoUrl, String branch, Path targetDir) {
//        try {
//            log.info("Cloning {} (branch: {}) into {}", repoUrl, branch, targetDir);
//            try (Git ignored = Git.cloneRepository()
//                    .setURI(repoUrl)
//                    .setBranch(branch)
//                    .setDepth(1)
//                    .setTimeout(30)
//                    .setDirectory(targetDir.toFile())
//                    .call()) {
//                return targetDir;
//            }
//        } catch (Exception e) {
//            log.error("Cloning failed", e);
//            throw new DeploymentException("Failed to clone repository: " + repoUrl, e);
//        }
        try {
            log.info("Cloning {} (branch: {}) into {}", repoUrl, branch, targetDir);
            ProcessBuilder pb = new ProcessBuilder(
                    "git", "clone", "--depth", "1", "--branch", branch, repoUrl, targetDir.toString()
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new DeploymentException("git clone failed (exit " + exitCode + "): " + output);
            }
            return targetDir;
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw new DeploymentException("Failed to clone repository: " + repoUrl + " - " + e.getMessage(), e);
        }
    }
}
