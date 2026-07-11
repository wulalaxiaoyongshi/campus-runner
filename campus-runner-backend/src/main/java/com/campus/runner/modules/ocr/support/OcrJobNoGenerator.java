package com.campus.runner.modules.ocr.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * OCR 任务编号生成器。
 *
 * 编号示例：
 * OCR202607071430251239876
 *
 * 说明：
 * 1. OCR + 年月日时分秒毫秒 + 4位随机数。
 * 2. 数据库 ocr_job.job_no 有唯一索引兜底。
 * 3. 企业级生产环境可以替换成雪花算法。
 */
public final class OcrJobNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private OcrJobNoGenerator() {
    }

    public static String generate() {
        int random = ThreadLocalRandom.current().nextInt(1000, 10000);
        return "OCR" + LocalDateTime.now().format(FORMATTER) + random;
    }
}