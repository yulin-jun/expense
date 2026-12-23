package com.expense.dto.invoice;

import lombok.Data;

import java.util.List;

/** OCR 服务返回的原始识别结果 */
@Data
public class OcrEngineResult {
    private String file;
    private Integer count;
    private Integer pages;
    private String text;
    private List<Line> lines;

    @Data
    public static class Line {
        private String text;
        private Double score;
        private Integer page;
        /** 检测框四点坐标 [[x,y],...]，用于表格列对齐解析 */
        private List<List<Double>> box;
    }
}
