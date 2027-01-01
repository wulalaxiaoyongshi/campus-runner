package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.modules.ai.vo.OpsAiDataPointVO;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class CsvOpsAiExportFileGenerator
        implements OpsAiExportFileGenerator {

    @Override
    public String format() {
        return "CSV";
    }

    @Override
    public OpsAiGeneratedArtifact generate(
            OpsAiExportDocument document,
            boolean includeChart
    ) {
        StringBuilder builder = new StringBuilder();

        // UTF-8 BOM，提升 Excel 打开中文 CSV 的兼容性。
        builder.append('\uFEFF');
        builder.append("section,key,value\r\n");
        row(builder, "summary", "queryNo",
                document.queryNo());
        row(builder, "summary", "question",
                document.question());
        row(builder, "summary", "answer",
                document.answer());
        row(builder, "summary", "confidence",
                document.confidence());
        row(builder, "summary", "dataAsOf",
                document.dataAsOf());

        builder.append("\r\nseries,metric,x,y\r\n");

        for (OpsAiDataSeriesVO series
                : document.series()) {
            if (series == null
                    || series.getValues() == null) {
                continue;
            }
            for (OpsAiDataPointVO point
                    : series.getValues()) {
                builder.append("series,")
                        .append(csv(series.getName()))
                        .append(',')
                        .append(csv(
                                point == null
                                        ? null
                                        : point.getX()
                        ))
                        .append(',')
                        .append(csv(
                                point == null
                                        ? null
                                        : point.getY()
                        ))
                        .append("\r\n");
            }
        }

        byte[] bytes = builder.toString()
                .getBytes(StandardCharsets.UTF_8);

        return new OpsAiGeneratedArtifact(
                fileName(document, "csv"),
                "csv",
                "text/csv; charset=UTF-8",
                bytes
        );
    }

    private void row(
            StringBuilder builder,
            String section,
            String key,
            Object value
    ) {
        builder.append(csv(section))
                .append(',')
                .append(csv(key))
                .append(',')
                .append(csv(value))
                .append("\r\n");
    }

    private String csv(Object value) {
        String text = value == null
                ? ""
                : String.valueOf(value);
        return "\""
                + text.replace("\"", "\"\"")
                + "\"";
    }

    private String fileName(
            OpsAiExportDocument document,
            String extension
    ) {
        return "ops-ai-query-"
                + document.queryId()
                + "."
                + extension;
    }
}
