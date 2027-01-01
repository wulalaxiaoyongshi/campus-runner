package com.campus.runner.modules.ai.operations.export;

public record OpsAiGeneratedArtifact(
        String originalName,
        String extension,
        String mimeType,
        byte[] bytes
) {
}
