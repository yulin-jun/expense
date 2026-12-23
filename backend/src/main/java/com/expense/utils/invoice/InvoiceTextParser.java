package com.expense.utils.invoice;

import com.expense.dto.invoice.OcrEngineResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 发票 OCR 文本解析：仅提取发票号码、发票类型、开票日期三个字段。
 * <p>OCR 返回坐标时按 y 聚类成行、按 x 排序后再匹配，兼容 PDF 文本层标签与值分块的情况。</p>
 */
public final class InvoiceTextParser {

    private static final Pattern INVOICE_NO = Pattern.compile("发票号码\\s*[:：]?\\s*([0-9A-Za-z]{6,32})");
    private static final Pattern DATE_WITH_LABEL = Pattern.compile(
            "开票日期\\s*[:：]?\\s*([0-9]{4}\\s*[年/-]\\s*[0-9]{1,2}\\s*[月/-]\\s*[0-9]{1,2})");
    private static final Pattern DATE_ANY = Pattern.compile(
            "([0-9]{4}\\s*[年/-]\\s*[0-9]{1,2}\\s*[月/-]\\s*[0-9]{1,2})");
    private static final Pattern NO_FALLBACK = Pattern.compile("(?:^|\\n|\\s)No[.:：\\s]*([A-Za-z0-9]{6,32})");

    private InvoiceTextParser() {
    }

    public static ParsedInvoice parse(OcrEngineResult result) {
        if (result == null) {
            return null;
        }
        List<Token> tokens = new ArrayList<>();
        List<Double> scores = new ArrayList<>();
        if (result.getLines() != null && !result.getLines().isEmpty()) {
            for (OcrEngineResult.Line line : result.getLines()) {
                if (line == null || line.getText() == null) {
                    continue;
                }
                String text = normalize(line.getText());
                if (text.isEmpty()) {
                    continue;
                }
                tokens.add(new Token(text, toBounds(line.getBox())));
                scores.add(line.getScore() == null ? 0.0 : line.getScore());
            }
        }
        if (tokens.isEmpty() && result.getText() != null) {
            for (String raw : result.getText().split("\\R")) {
                String text = normalize(raw);
                if (!text.isEmpty()) {
                    tokens.add(new Token(text, null));
                    scores.add(0.0);
                }
            }
        }
        if (tokens.isEmpty()) {
            return null;
        }

        String fullText = String.join("\n", buildRows(tokens));

        ParsedInvoice invoice = new ParsedInvoice();
        invoice.invoiceNo = firstGroup(INVOICE_NO, fullText);
        if (invoice.invoiceNo == null) {
            invoice.invoiceNo = firstGroup(NO_FALLBACK, fullText);
        }
        invoice.invoiceDate = parseDate(firstGroup(DATE_WITH_LABEL, fullText));
        if (invoice.invoiceDate == null) {
            invoice.invoiceDate = parseDate(firstGroup(DATE_ANY, fullText));
        }
        invoice.invoiceType = detectType(fullText.replaceAll("\\s+", ""));

        double sum = 0;
        for (Double score : scores) {
            sum += score;
        }
        double avg = scores.isEmpty() ? 0 : sum / scores.size();
        invoice.confidence = BigDecimal.valueOf(avg * 100).setScale(2, RoundingMode.HALF_UP);
        return invoice;
    }

    /** 按坐标还原可视文本行；无坐标时按原顺序逐行返回 */
    private static List<String> buildRows(List<Token> tokens) {
        List<Token> boxed = new ArrayList<>();
        List<String> rows = new ArrayList<>();
        for (Token token : tokens) {
            if (token.bounds == null) {
                rows.add(token.text);
            } else {
                boxed.add(token);
            }
        }
        if (boxed.isEmpty()) {
            return rows;
        }
        double medianHeight = boxed.stream().map(t -> t.bounds[3] - t.bounds[1]).sorted()
                .skip(boxed.size() / 2).findFirst().orElse(20.0);
        double tolerance = Math.max(4.0, medianHeight * 0.65);
        boxed.sort(Comparator.comparingDouble(t -> t.centerY()));

        List<List<Token>> grouped = new ArrayList<>();
        List<Double> rowCenters = new ArrayList<>();
        for (Token token : boxed) {
            int target = -1;
            for (int i = grouped.size() - 1; i >= 0; i--) {
                if (Math.abs(token.centerY() - rowCenters.get(i)) <= tolerance) {
                    target = i;
                    break;
                }
            }
            if (target < 0) {
                List<Token> row = new ArrayList<>();
                row.add(token);
                grouped.add(row);
                rowCenters.add(token.centerY());
            } else {
                List<Token> row = grouped.get(target);
                row.add(token);
                rowCenters.set(target, (rowCenters.get(target) * (row.size() - 1) + token.centerY()) / row.size());
            }
        }
        List<String> result = new ArrayList<>();
        for (int i = 0; i < grouped.size(); i++) {
            List<Token> row = grouped.get(i);
            row.sort(Comparator.comparingDouble(t -> t.bounds[0]));
            StringBuilder sb = new StringBuilder();
            for (Token token : row) {
                sb.append(token.text);
            }
            result.add(sb.toString());
        }
        result.addAll(rows);
        return result;
    }

    private static Integer detectType(String compact) {
        if (compact.contains("专用发票")) {
            return 1;
        }
        if (compact.contains("普通发票")) {
            return 2;
        }
        if (compact.contains("电子发票") || compact.contains("全电发票")) {
            return 3;
        }
        if (compact.contains("火车票") || (compact.contains("铁路") && compact.contains("客票"))) {
            return 4;
        }
        if (compact.contains("出租车")) {
            return 5;
        }
        if (compact.contains("航空") || compact.contains("行程单")) {
            return 6;
        }
        return 7;
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null) {
            return null;
        }
        Matcher m = DATE_ANY.matcher(raw);
        if (!m.find()) {
            return null;
        }
        String[] parts = m.group(1).split("[年月日/\\-]");
        try {
            return LocalDate.of(Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()));
        } catch (Exception e) {
            return null;
        }
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String text = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim();
        return text.replace('￥', '¥');
    }

    private static String firstGroup(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        if (m.find()) {
            String value = m.group(1).trim();
            return value.isEmpty() ? null : value;
        }
        return null;
    }

    /** 将四点检测框转换为 [x0, y0, x1, y1] */
    private static double[] toBounds(List<List<Double>> box) {
        if (box == null || box.size() < 2) {
            return null;
        }
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (List<Double> point : box) {
            if (point == null || point.size() < 2 || point.get(0) == null || point.get(1) == null) {
                continue;
            }
            x0 = Math.min(x0, point.get(0));
            y0 = Math.min(y0, point.get(1));
            x1 = Math.max(x1, point.get(0));
            y1 = Math.max(y1, point.get(1));
        }
        if (x0 > x1 || y0 > y1) {
            return null;
        }
        return new double[]{x0, y0, x1, y1};
    }

    private static final class Token {
        final String text;
        final double[] bounds;

        Token(String text, double[] bounds) {
            this.text = text;
            this.bounds = bounds;
        }

        double centerY() {
            return (bounds[1] + bounds[3]) / 2;
        }
    }

    /** 结构化发票识别结果（仅三个字段） */
    public static class ParsedInvoice {
        public String invoiceNo;
        public Integer invoiceType;
        public LocalDate invoiceDate;
        public BigDecimal confidence = BigDecimal.ZERO;
    }
}
