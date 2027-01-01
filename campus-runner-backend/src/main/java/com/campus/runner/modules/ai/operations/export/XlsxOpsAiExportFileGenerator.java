package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.vo.OpsAiDataPointVO;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;

@Component
public class XlsxOpsAiExportFileGenerator
        implements OpsAiExportFileGenerator {

    @Override
    public String format() {
        return "XLSX";
    }

    @Override
    public OpsAiGeneratedArtifact generate(
            OpsAiExportDocument document,
            boolean includeChart
    ) {
        try (XSSFWorkbook workbook =
                     new XSSFWorkbook();
             ByteArrayOutputStream output =
                     new ByteArrayOutputStream()) {

            createSummarySheet(workbook, document);
            XSSFSheet dataSheet =
                    createDataSheet(workbook, document);

            if (includeChart) {
                createChart(dataSheet);
            }

            workbook.write(output);

            return new OpsAiGeneratedArtifact(
                    "ops-ai-query-"
                            + document.queryId()
                            + ".xlsx",
                    "xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    output.toByteArray()
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "XLSX导出生成失败"
            );
        }
    }

    private void createSummarySheet(
            XSSFWorkbook workbook,
            OpsAiExportDocument document
    ) {
        Sheet sheet = workbook.createSheet("分析摘要");
        CellStyle header = headerStyle(workbook);

        writeRow(sheet, 0, header,
                "字段", "内容");
        writeRow(sheet, 1, null,
                "查询编号", document.queryNo());
        writeRow(sheet, 2, null,
                "问题", document.question());
        writeRow(sheet, 3, null,
                "回答", document.answer());
        writeRow(sheet, 4, null,
                "置信度", document.confidence());
        writeRow(sheet, 5, null,
                "数据时间", document.dataAsOf());
        writeRow(sheet, 6, null,
                "限制", String.join(
                        "；",
                        document.limitations()
                ));

        sheet.setColumnWidth(0, 20 * 256);
        sheet.setColumnWidth(1, 100 * 256);
    }

    private XSSFSheet createDataSheet(
            XSSFWorkbook workbook,
            OpsAiExportDocument document
    ) {
        XSSFSheet sheet =
                workbook.createSheet("指标数据");
        CellStyle header = headerStyle(workbook);

        writeRow(sheet, 0, header, "指标", "维度", "数值");

        int rowIndex = 1;
        for (OpsAiDataSeriesVO series
                : document.series()) {
            if (series == null
                    || series.getValues() == null) {
                continue;
            }
            for (OpsAiDataPointVO point
                    : series.getValues()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(
                        safe(series.getName())
                );
                row.createCell(1).setCellValue(
                        point == null
                                ? ""
                                : safe(point.getX())
                );
                if (point != null
                        && point.getY() != null) {
                    row.createCell(2).setCellValue(
                            point.getY().doubleValue()
                    );
                }
            }
        }

        sheet.setColumnWidth(0, 28 * 256);
        sheet.setColumnWidth(1, 28 * 256);
        sheet.setColumnWidth(2, 18 * 256);
        return sheet;
    }

    private void createChart(XSSFSheet sheet) {
        int lastRow = sheet.getLastRowNum();
        if (lastRow < 1) {
            return;
        }

        XSSFDrawing drawing =
                sheet.createDrawingPatriarch();
        ClientAnchor anchor =
                drawing.createAnchor(
                        0, 0, 0, 0,
                        4, 1, 14, 20
                );

        XSSFChart chart =
                drawing.createChart(anchor);
        chart.setTitleText("运营指标");
        chart.setTitleOverlay(false);

        XDDFCategoryAxis bottomAxis =
                chart.createCategoryAxis(
                        AxisPosition.BOTTOM
                );
        XDDFValueAxis leftAxis =
                chart.createValueAxis(
                        AxisPosition.LEFT
                );
        leftAxis.setCrosses(
                AxisCrosses.AUTO_ZERO
        );

        XDDFDataSource<String> categories =
                XDDFDataSourcesFactory
                        .fromStringCellRange(
                                sheet,
                                new org.apache.poi.ss.util.CellRangeAddress(
                                        1, lastRow, 0, 0
                                )
                        );

        XDDFNumericalDataSource<Double> values =
                XDDFDataSourcesFactory
                        .fromNumericCellRange(
                                sheet,
                                new org.apache.poi.ss.util.CellRangeAddress(
                                        1, lastRow, 2, 2
                                )
                        );

        XDDFChartData data =
                chart.createData(
                        ChartTypes.BAR,
                        bottomAxis,
                        leftAxis
                );
        XDDFChartData.Series series =
                data.addSeries(categories, values);
        series.setTitle("数值", null);
        chart.plot(data);
    }

    private CellStyle headerStyle(
            Workbook workbook
    ) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    /**
     * 向指定行写入任意数量的单元格。
     *
     * Object... values 表示可以传入两列、三列或更多列，
     * 例如：
     *
     * writeRow(sheet, 0, style, "字段", "内容");
     * writeRow(sheet, 0, style, "指标", "维度", "数值");
     */
    private void writeRow(
            Sheet sheet,
            int rowIndex,
            CellStyle style,
            Object... values
    ) {
        Row row = sheet.createRow(rowIndex);

        if (values == null || values.length == 0) {
            return;
        }

        for (int columnIndex = 0;
             columnIndex < values.length;
             columnIndex++) {

            Cell cell = row.createCell(columnIndex);

            Object value = values[columnIndex];

            /*
             * 当前摘要表主要展示文本，
             * 因此统一通过 safe() 转成字符串写入。
             */
            cell.setCellValue(safe(value));

            if (style != null) {
                cell.setCellStyle(style);
            }
        }
    }

    private String safe(Object value) {
        return value == null
                ? ""
                : String.valueOf(value);
    }
}
