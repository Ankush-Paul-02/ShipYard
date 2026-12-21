package com.example.shipyard.core.port;

import java.nio.file.Path;

public interface GitCloner {
    Path cloneRepository(String repoUrl, String branch, Path targetDir);
}
