package com.campus.runner.modules.ai.operations.export;

public interface OpsAiExportFileGenerator {

    String format();

    OpsAiGeneratedArtifact generate(
            OpsAiExportDocument document,
            boolean includeChart
    );
}
