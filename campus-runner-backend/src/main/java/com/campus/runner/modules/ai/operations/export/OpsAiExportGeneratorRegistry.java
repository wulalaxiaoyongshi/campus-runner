package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class OpsAiExportGeneratorRegistry {

    private final Map<String, OpsAiExportFileGenerator>
            generators;

    public OpsAiExportGeneratorRegistry(
            List<OpsAiExportFileGenerator> candidates
    ) {
        Map<String, OpsAiExportFileGenerator> map =
                new LinkedHashMap<>();

        for (OpsAiExportFileGenerator candidate
                : candidates) {
            String key = candidate.format()
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (map.putIfAbsent(key, candidate) != null) {
                throw new IllegalStateException(
                        "duplicate export generator: " + key
                );
            }
        }

        this.generators = Map.copyOf(map);
    }

    public OpsAiExportFileGenerator get(String format) {
        if (format == null) {
            throw new BusinessException(
                    OpsAiErrorCode.UNSUPPORTED_EXPORT_FORMAT
            );
        }

        OpsAiExportFileGenerator generator =
                generators.get(
                        format.trim()
                                .toUpperCase(Locale.ROOT)
                );

        if (generator == null) {
            throw new BusinessException(
                    OpsAiErrorCode.UNSUPPORTED_EXPORT_FORMAT
            );
        }

        return generator;
    }
}
