package com.campus.runner.modules.ai.operations.export;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class OpsAiExportNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    public String nextJobNo() {
        return "AOE"
                + LocalDateTime.now().format(FORMATTER)
                + ThreadLocalRandom.current()
                .nextInt(1000, 10000);
    }
}
