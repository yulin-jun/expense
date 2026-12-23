package com.expense.utils.invoice;

import com.expense.dto.invoice.OcrEngineResult;
import com.expense.entity.invoice.InvoiceItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从 OCR 文本行中提取结构化发票字段。
 * <p>面向常见增值税发票 / 电子发票版式，识别失败的字段留空，后续可在发票池人工校对。</p>
 */
public final class InvoiceTextParser {

    private static final Pattern DATE_CN = Pattern.compile("(\\d{4})\\s*[年/-]\\s*(\\d{1,2})\\s*[月/-]\\s*(\\d{1,2})");
    private static final Pattern NUMBER = Pattern.compile("^-?[0-9,]+(?:\\.\\d+)?%?$");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private InvoiceTextParser() {
    }

    public static ParsedInvoice parse(OcrEngineResult result) {
        if (result == null) {
            return null;
        }
        List<String> texts = new ArrayList<>();
        List<Double> scores = new ArrayList<>();
        if (result.getLines() != null && !result.getLines().isEmpty()) {
            for (OcrEngineResult.Line line : result.getLines()) {
                if (line == null || line.getText() == null) {
                    continue;
                }
                String t = line.getText().trim();
                if (t.isEmpty()) {
                    continue;
                }
                texts.add(t);
                scores.add(line.getScore() == null ? 0.0 : line.getScore());
            }
        } else if (result.getText() != null) {
            for (String raw : result.getText().split("\\R")) {
                String t = raw.trim();
                if (!t.isEmpty()) {
                    texts.add(t);
                    scores.add(0.0);
                }
            }
        }
        if (texts.isEmpty()) {
            return null;
        }

        String fullText = String.join("\n", texts);
        ParsedInvoice invoice = new ParsedInvoice();
        invoice.invoiceNo = matchGroup(fullText, "发票号码\\s*[:：]?\\s*([A-Za-z0-9]{6,32})");
        if (invoice.invoiceNo == null) {
            invoice.invoiceNo = matchGroup(fullText, "(?:^|\\n)\\s*No[.:：\\s]*([A-Za-z0-9]{6,32})");
        }
        invoice.invoiceCode = orEmpty(matchGroup(fullText, "发票代码\\s*[:：]?\\s*([A-Za-z0-9]{6,20})"));
        invoice.checkCode = orEmpty(matchGroup(fullText, "校验码\\s*[:：]?\\s*([A-Za-z0-9]{6,32})"));

        String dateStr = matchGroup(fullText, "开票日期\\s*[:：]?\\s*([0-9年月日/\\-]+)");
        LocalDate date = parseDate(dateStr);
        if (date == null) {
            date = parseDate(matchGroup(fullText, "(\\d{4}\\s*[年/-]\\s*\\d{1,2}\\s*[月/-]\\s*\\d{1,2})"));
        }
        invoice.invoiceDate = date;

        invoice.invoiceType = detectType(fullText.replaceAll("\\s+", ""));
        parseBuyerSeller(texts, invoice);
        parseAmounts(fullText, invoice);
        parseItems(texts, invoice);

        double sum = 0;
        for (Double s : scores) {
            sum += s;
        }
        double avg = scores.isEmpty() ? 0 : sum / scores.size();
        invoice.confidence = BigDecimal.valueOf(avg * 100).setScale(2, RoundingMode.HALF_UP);
        return invoice;
    }

    private static Integer detectType(String compact) {
        if (compact.contains("增值税专用发票") || (compact.contains("专用发票") && !compact.contains("普通发票"))) {
            return 1;
        }
        if (compact.contains("电子发票") || compact.contains("全电发票")) {
            return 3;
        }
        if (compact.contains("普通发票") || compact.contains("增值税普通")) {
            return 2;
        }
        if (compact.contains("火车票") || compact.contains("铁路") && compact.contains("客票")) {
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

    private static void parseBuyerSeller(List<String> texts, ParsedInvoice invoice) {
        // 默认先出现购买方，再出现销售方
        String section = "buyer";
        for (String raw : texts) {
            String compact = raw.replaceAll("\\s+", "");
            if (compact.startsWith("购买方")) {
                section = "buyer";
                parseInlineName(compact, "buyer", invoice);
                continue;
            }
            if (compact.startsWith("销售方")) {
                section = "seller";
                parseInlineName(compact, "seller", invoice);
                continue;
            }
            String norm = raw.replace('：', ':').trim();
            if (norm.startsWith("名称:") || norm.startsWith("名 称:")) {
                String value = cleanValue(norm.substring(norm.indexOf(':') + 1), 128);
                if ("buyer".equals(section) && isBlank(invoice.buyerName)) {
                    invoice.buyerName = value;
                } else if ("seller".equals(section) && isBlank(invoice.sellerName)) {
                    invoice.sellerName = value;
                } else if (isBlank(invoice.buyerName)) {
                    invoice.buyerName = value;
                } else if (isBlank(invoice.sellerName)) {
                    invoice.sellerName = value;
                }
            } else if (norm.startsWith("纳税人识别号:") || norm.startsWith("统一社会信用代码:")) {
                String value = cleanValue(norm.substring(norm.indexOf(':') + 1), 32);
                if ("buyer".equals(section) && isBlank(invoice.buyerTaxNo)) {
                    invoice.buyerTaxNo = value;
                } else if ("seller".equals(section) && isBlank(invoice.sellerTaxNo)) {
                    invoice.sellerTaxNo = value;
                } else if (isBlank(invoice.buyerTaxNo)) {
                    invoice.buyerTaxNo = value;
                } else if (isBlank(invoice.sellerTaxNo)) {
                    invoice.sellerTaxNo = value;
                }
            }
        }
    }

    private static void parseInlineName(String compact, String section, ParsedInvoice invoice) {
        int idx = compact.indexOf("名称:");
        if (idx < 0) {
            return;
        }
        String value = cleanValue(compact.substring(idx + 3), 128);
        if (value.isEmpty()) {
            return;
        }
        if ("buyer".equals(section) && isBlank(invoice.buyerName)) {
            invoice.buyerName = value;
        } else if ("seller".equals(section) && isBlank(invoice.sellerName)) {
            invoice.sellerName = value;
        }
    }

    private static void parseAmounts(String text, ParsedInvoice invoice) {
        String total = matchGroup(text, "小写\\s*[:：]?\\s*[¥￥]?\\s*([0-9,]+(?:\\.\\d{1,2})?)");
        if (total == null) {
            total = matchGroup(text, "价税合计[^0-9\\n]{0,20}[¥￥]?\\s*([0-9,]+(?:\\.\\d{1,2})?)");
        }
        String tax = matchGroup(text, "合\\s*计\\s*税\\s*额\\s*[:：]?\\s*[¥￥]?\\s*([0-9,]+(?:\\.\\d{1,2})?)");
        if (tax == null) {
            tax = matchGroup(text, "税\\s*额\\s*合\\s*计\\s*[:：]?\\s*[¥￥]?\\s*([0-9,]+(?:\\.\\d{1,2})?)");
        }
        String withoutTax = matchGroup(text, "合\\s*计\\s*金\\s*额\\s*[:：]?\\s*[¥￥]?\\s*([0-9,]+(?:\\.\\d{1,2})?)");
        if (withoutTax == null) {
            withoutTax = matchGroup(text, "金\\s*额\\s*合\\s*计\\s*[:：]?\\s*[¥￥]?\\s*([0-9,]+(?:\\.\\d{1,2})?)");
        }
        BigDecimal totalAmt = parseMoney(total);
        BigDecimal taxAmt = parseMoney(tax);
        BigDecimal withoutAmt = parseMoney(withoutTax);
        if (totalAmt == null && withoutAmt != null && taxAmt != null) {
            totalAmt = withoutAmt.add(taxAmt);
        }
        if (taxAmt == null && totalAmt != null && withoutAmt != null) {
            taxAmt = totalAmt.subtract(withoutAmt).max(BigDecimal.ZERO);
        }
        if (withoutAmt == null && totalAmt != null && taxAmt != null) {
            withoutAmt = totalAmt.subtract(taxAmt).max(BigDecimal.ZERO);
        }
        invoice.totalAmount = totalAmt == null ? BigDecimal.ZERO : totalAmt;
        invoice.taxAmount = taxAmt == null ? BigDecimal.ZERO : taxAmt;
        invoice.withoutTaxAmount = withoutAmt == null ? BigDecimal.ZERO : withoutAmt;
    }

    /** 解析明细区：支持「整行多字段」或「每格一行」两种 OCR 输出 */
    private static void parseItems(List<String> texts, ParsedInvoice invoice) {
        int start = -1;
        int end = texts.size();
        for (int i = 0; i < texts.size(); i++) {
            String compact = texts.get(i).replaceAll("\\s+", "");
            if (start < 0 && (compact.contains("项目名称") || compact.contains("货物或应税劳务"))) {
                start = i + 1;
                continue;
            }
            if (start >= 0 && (compact.startsWith("合计") || compact.contains("价税合计"))) {
                end = i;
                break;
            }
        }
        if (start < 0) {
            return;
        }
        List<String> cells = new ArrayList<>();
        for (int i = start; i < end; i++) {
            String t = texts.get(i).trim();
            if (!t.isEmpty()) {
                cells.add(t);
            }
        }
        List<InvoiceItem> items = new ArrayList<>();
        int idx = 0;
        while (idx < cells.size()) {
            String cell = cells.get(idx);
            String compact = cell.replaceAll("\\s+", "");
            if (isTableHeader(compact) || isLabelLine(compact)) {
                idx++;
                continue;
            }
            // 整行形式
            String[] parts = cell.split("\\s+");
            if (parts.length >= 4 && hasCjk(parts[0]) && allNumericOrRate(parts, 1)) {
                InvoiceItem item = buildItem(parts[0], java.util.Arrays.asList(parts).subList(1, parts.length));
                if (item != null) {
                    items.add(item);
                }
                idx++;
                continue;
            }
            // 每格一行形式：文本行 + 后续数字格
            if (hasCjk(cell) && !cell.matches(".*\\d.*")) {
                List<String> nums = new ArrayList<>();
                int j = idx + 1;
                while (j < cells.size() && cells.get(j).trim().matches("[¥￥]?-?[0-9,]+(?:\\.\\d+)?%?")) {
                    nums.add(cells.get(j).trim().replace("¥", "").replace("￥", ""));
                    j++;
                }
                if (!nums.isEmpty()) {
                    InvoiceItem item = buildItem(cell, nums);
                    if (item != null) {
                        items.add(item);
                    }
                    idx = j;
                    continue;
                }
            }
            idx++;
        }
        int no = 1;
        for (InvoiceItem item : items) {
            item.setItemNo(no++);
        }
        invoice.items = items;
    }

    private static InvoiceItem buildItem(String goodsName, List<String> rawNums) {
        String name = cleanValue(goodsName, 255);
        if (name.isEmpty()) {
            return null;
        }
        List<String> nums = new ArrayList<>(rawNums);
        BigDecimal taxRate = null;
        if (!nums.isEmpty() && nums.get(nums.size() - 1).endsWith("%")) {
            taxRate = parseRate(nums.remove(nums.size() - 1));
        }
        List<BigDecimal> values = new ArrayList<>();
        for (String n : nums) {
            BigDecimal v = parseMoney(n.replace("%", ""));
            if (v == null) {
                break;
            }
            values.add(v);
        }
        if (values.isEmpty()) {
            return null;
        }
        InvoiceItem item = new InvoiceItem();
        item.setGoodsName(name);
        item.setSpec("");
        item.setUnit("");
        BigDecimal amount = BigDecimal.ZERO;
        if (values.size() == 1) {
            amount = values.get(0);
        } else if (values.size() == 2) {
            amount = values.get(0);
            taxRate = taxRate == null ? parseRate(values.get(1).stripTrailingZeros().toPlainString()) : taxRate;
        } else {
            item.setQuantity(values.get(0));
            item.setUnitPrice(values.get(1));
            amount = values.get(2);
            if (values.size() >= 4) {
                item.setTaxAmount(values.get(3));
            }
        }
        item.setAmount(amount);
        if (taxRate != null) {
            item.setTaxRate(taxRate);
            if (item.getTaxAmount() == null) {
                item.setTaxAmount(amount.multiply(taxRate).divide(HUNDRED, 2, RoundingMode.HALF_UP));
            }
        }
        if (item.getQuantity() == null) {
            item.setQuantity(BigDecimal.ZERO);
        }
        if (item.getUnitPrice() == null) {
            item.setUnitPrice(BigDecimal.ZERO);
        }
        if (item.getTaxRate() == null) {
            item.setTaxRate(BigDecimal.ZERO);
        }
        if (item.getTaxAmount() == null) {
            item.setTaxAmount(BigDecimal.ZERO);
        }
        return item;
    }

    private static boolean isTableHeader(String compact) {
        return compact.matches("(项目名称|货物或应税劳务.*|规格型号|单位|数量|单价|金额|税率|税额|备注)+");
    }

    private static boolean isLabelLine(String compact) {
        return compact.startsWith("名称") || compact.startsWith("纳税人识别号") || compact.startsWith("地址")
                || compact.startsWith("开户行") || compact.startsWith("规格型号");
    }

    private static boolean allNumericOrRate(String[] parts, int from) {
        for (int i = from; i < parts.length; i++) {
            if (!parts[i].matches("[¥￥]?-?[0-9,]+(?:\\.\\d+)?%?")) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasCjk(String s) {
        for (int i = 0; i < s.length(); i++) {
            Character.UnicodeScript script = Character.UnicodeScript.of(s.charAt(i));
            if (script == Character.UnicodeScript.HAN) {
                return true;
            }
        }
        return false;
    }

    private static BigDecimal parseMoney(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.replace(",", "").replace("¥", "").replace("￥", "").replace("%", "").trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal parseRate(String raw) {
        String s = raw.replace("%", "").replace(",", "").trim();
        try {
            return new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null) {
            return null;
        }
        Matcher m = DATE_CN.matcher(raw);
        if (!m.find()) {
            return null;
        }
        try {
            int y = Integer.parseInt(m.group(1));
            int mo = Integer.parseInt(m.group(2));
            int d = Integer.parseInt(m.group(3));
            return LocalDate.of(y, mo, d);
        } catch (Exception e) {
            return null;
        }
    }

    private static String matchGroup(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (m.find()) {
            String v = m.group(1).trim();
            return v.isEmpty() ? null : v;
        }
        return null;
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String cleanValue(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        String v = raw.trim();
        if (v.length() > maxLen) {
            return v.substring(0, maxLen);
        }
        return v;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** 结构化发票识别结果 */
    public static class ParsedInvoice {
        public String invoiceNo;
        public String invoiceCode;
        public Integer invoiceType;
        public LocalDate invoiceDate;
        public String buyerName = "";
        public String buyerTaxNo = "";
        public String sellerName = "";
        public String sellerTaxNo = "";
        public BigDecimal totalAmount = BigDecimal.ZERO;
        public BigDecimal taxAmount = BigDecimal.ZERO;
        public BigDecimal withoutTaxAmount = BigDecimal.ZERO;
        public String checkCode = "";
        public BigDecimal confidence = BigDecimal.ZERO;
        public List<InvoiceItem> items = new ArrayList<>();
    }
}
