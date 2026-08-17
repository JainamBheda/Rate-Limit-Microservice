package com.example.ratelimiter.support;

public final class DockerConditions {

    private DockerConditions() {
    }

    public static boolean isDockerAvailable() {
        try {
            org.testcontainers.DockerClientFactory.instance().isDockerAvailable();
            return org.testcontainers.DockerClientFactory.instance().isDockerAvailable();
        } catch (Exception ex) {
            return false;
        }
    }
}
