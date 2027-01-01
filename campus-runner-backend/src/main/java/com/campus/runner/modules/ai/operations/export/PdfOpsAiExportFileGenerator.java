package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.vo.OpsAiDataPointVO;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;

@Component
@RequiredArgsConstructor
public class PdfOpsAiExportFileGenerator
        implements OpsAiExportFileGenerator {

    private final OpsAiExportProperties properties;

    @Override
    public String format() {
        return "PDF";
    }

    @Override
    public OpsAiGeneratedArtifact generate(
            OpsAiExportDocument document,
            boolean includeChart
    ) {
        if (!StringUtils.hasText(
                properties.getPdfFontPath())) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "PDF中文字体路径未配置"
            );
        }

        try (ByteArrayOutputStream output =
                     new ByteArrayOutputStream()) {
            Document pdf = new Document(
                    PageSize.A4,
                    36, 36, 36, 36
            );
            PdfWriter.getInstance(pdf, output);

            BaseFont baseFont = BaseFont.createFont(
                    properties.getPdfFontPath(),
                    BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED
            );
            Font titleFont =
                    new Font(baseFont, 16, Font.BOLD);
            Font normalFont =
                    new Font(baseFont, 10, Font.NORMAL);
            Font headerFont =
                    new Font(baseFont, 10, Font.BOLD);

            pdf.open();
            pdf.add(new Paragraph(
                    "运营数据 AI 分析导出",
                    titleFont
            ));
            pdf.add(new Paragraph(
                    "查询编号：" + safe(document.queryNo()),
                    normalFont
            ));
            pdf.add(new Paragraph(
                    "问题：" + safe(document.question()),
                    normalFont
            ));
            pdf.add(new Paragraph(
                    "回答：" + safe(document.answer()),
                    normalFont
            ));
            pdf.add(new Paragraph(
                    "置信度："
                            + safe(document.confidence()),
                    normalFont
            ));
            pdf.add(Chunk.NEWLINE);

            PdfPTable table =
                    new PdfPTable(new float[]{3, 3, 2});
            table.setWidthPercentage(100F);

            header(table, "指标", headerFont);
            header(table, "维度", headerFont);
            header(table, "数值", headerFont);

            for (OpsAiDataSeriesVO series
                    : document.series()) {
                if (series == null
                        || series.getValues() == null) {
                    continue;
                }
                for (OpsAiDataPointVO point
                        : series.getValues()) {
                    cell(table, series.getName(), normalFont);
                    cell(
                            table,
                            point == null
                                    ? null
                                    : point.getX(),
                            normalFont
                    );
                    cell(
                            table,
                            point == null
                                    ? null
                                    : point.getY(),
                            normalFont
                    );
                }
            }

            pdf.add(table);

            if (includeChart) {
                pdf.add(Chunk.NEWLINE);
                pdf.add(new Paragraph(
                        "图表说明：图表数据与上表一致，"
                                + "前端可根据导出数据生成可视化。",
                        normalFont
                ));
            }

            if (!document.limitations().isEmpty()) {
                pdf.add(Chunk.NEWLINE);
                pdf.add(new Paragraph(
                        "限制与说明：",
                        headerFont
                ));
                for (String limitation
                        : document.limitations()) {
                    pdf.add(new Paragraph(
                            "• " + limitation,
                            normalFont
                    ));
                }
            }

            pdf.close();

            return new OpsAiGeneratedArtifact(
                    "ops-ai-query-"
                            + document.queryId()
                            + ".pdf",
                    "pdf",
                    "application/pdf",
                    output.toByteArray()
            );
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "PDF导出生成失败"
            );
        }
    }

    private void header(
            PdfPTable table,
            String value,
            Font font
    ) {
        PdfPCell cell =
                new PdfPCell(new Phrase(value, font));
        cell.setPadding(6F);
        table.addCell(cell);
    }

    private void cell(
            PdfPTable table,
            Object value,
            Font font
    ) {
        PdfPCell cell =
                new PdfPCell(
                        new Phrase(safe(value), font)
                );
        cell.setPadding(5F);
        table.addCell(cell);
    }

    private String safe(Object value) {
        return value == null
                ? ""
                : String.valueOf(value);
    }
}
