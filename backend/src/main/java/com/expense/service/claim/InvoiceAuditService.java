package com.expense.service.claim;

import com.expense.dict.claim.ClaimDict;
import com.expense.dto.claim.ClaimRef;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.claim.ExpenseItem;
import com.expense.entity.rule.Rule;
import com.expense.entity.rule.RuleExecuteLog;
import com.expense.mapper.claim.ExpenseItemMapper;
import com.expense.mapper.rule.RuleExecuteLogMapper;
import com.expense.mapper.rule.RuleMapper;
import lombok.Data;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 报销单提交时的发票审核（机审）：仅执行与发票合规相关的四条规则
 * R001 重复报销 / R002 发票与明细金额一致性 / R003 置信度 / R004 开票时限。
 * 规则配置取自 rule 表，执行明细写入 rule_execute_log 供可解释性展示。
 */
@Service
public class InvoiceAuditService {

    private static final Log log = LogFactory.getLog(InvoiceAuditService.class);
    private static final List<String> RULE_CODES = List.of("R001", "R002", "R003", "R004");
    private static final BigDecimal MIN_CONFIDENCE = new BigDecimal("80");
    private static final BigDecimal AMOUNT_TOLERANCE = new BigDecimal("0.01");
    private static final long MAX_AGE_DAYS = 90;

    @Autowired
    private RuleMapper ruleMapper;
    @Autowired
    private RuleExecuteLogMapper logMapper;
    @Autowired
    private ExpenseItemMapper expenseItemMapper;

    public AuditOutcome audit(ExpenseClaim claim, List<ExpenseItem> items) {
        logMapper.deleteByClaimId(claim.getId());
        Map<String, Rule> rules = new LinkedHashMap<>();
        List<Rule> configured = ruleMapper.selectByCodes(RULE_CODES);
        if (configured != null) {
            for (Rule rule : configured) {
                if (rule.getStatus() == null || rule.getStatus() == 0) {
                    rules.put(rule.getRuleCode(), rule);
                }
            }
        }

        String batchNo = "AUD" + claim.getId() + "-" + System.currentTimeMillis();
        List<RuleExecuteLog> logs = new ArrayList<>();
        int riskScore = 0;
        int hitRuleCount = 0;
        int maxAction = 0;

        for (String code : RULE_CODES) {
            Rule rule = rules.get(code);
            boolean configuredRule = rule != null;
            if (!configuredRule) {
                rule = defaultRule(code);
            }
            List<Draft> hits = evaluate(code, claim, items);
            if (hits.isEmpty()) {
                logs.add(buildLog(batchNo, claim.getId(), rule, false, null));
                continue;
            }
            hitRuleCount++;
            for (Draft draft : hits) {
                logs.add(buildLog(batchNo, claim.getId(), rule, true, draft));
                riskScore += rule.getRiskScore() == null ? 0 : rule.getRiskScore();
                int action = rule.getAction() == null ? 1 : rule.getAction();
                maxAction = Math.max(maxAction, action);
            }
        }
        for (RuleExecuteLog row : logs) {
            logMapper.insert(row);
        }

        int auditResult;
        String summary;
        if (maxAction >= 3) {
            auditResult = ClaimDict.AuditResult.BLOCK.getCode();
            summary = "机审拦截：命中 " + hitRuleCount + " 条发票风险规则，请修改后重新提交";
        } else if (maxAction == 2) {
            auditResult = ClaimDict.AuditResult.WARN.getCode();
            summary = "机审通过但有警告：命中 " + hitRuleCount + " 条发票风险规则，请人工复核";
        } else {
            auditResult = ClaimDict.AuditResult.PASS.getCode();
            summary = "机审通过：未命中发票风险规则";
        }
        int riskLevel = riskScore >= 50 ? 3 : riskScore >= 25 ? 2 : 1;

        AuditOutcome outcome = new AuditOutcome();
        outcome.auditResult = auditResult;
        outcome.riskLevel = riskLevel;
        outcome.riskScore = riskScore;
        outcome.hitRuleCount = hitRuleCount;
        outcome.auditSummary = summary;
        outcome.status = auditResult == ClaimDict.AuditResult.BLOCK.getCode()
                ? ClaimDict.ClaimStatus.AUDIT_BLOCKED.getCode()
                : ClaimDict.ClaimStatus.PENDING_APPROVAL.getCode();
        log.info("发票机审完成：claimId=" + claim.getId() + "，结论=" + summary
                + "，分值=" + riskScore + "，命中规则=" + hitRuleCount);
        return outcome;
    }

    private List<Draft> evaluate(String code, ExpenseClaim claim, List<ExpenseItem> items) {
        return switch (code) {
            case "R001" -> checkDuplicate(claim, items);
            case "R002" -> checkAmountConsistency(claim, items);
            case "R003" -> checkConfidence(items);
            case "R004" -> checkInvoiceDate(items);
            default -> List.of();
        };
    }

    private List<Draft> checkDuplicate(ExpenseClaim claim, List<ExpenseItem> items) {
        List<Draft> hits = new ArrayList<>();
        for (ExpenseItem item : items) {
            String no = trim(item.getInvoiceNo());
            if (no.isEmpty()) {
                continue;
            }
            ClaimRef other = expenseItemMapper.findDuplicateClaim(no, claim.getId());
            if (other != null) {
                hits.add(Draft.item(item.getId(), no, "唯一未被其他单据使用的发票",
                        "发票号码 " + no + " 已在报销单 " + other.getClaimNo() + " 中使用，判定为重复报销"));
            }
        }
        return hits;
    }

    private List<Draft> checkAmountConsistency(ExpenseClaim claim, List<ExpenseItem> items) {
        List<Draft> hits = new ArrayList<>();
        boolean hasInvoice = false;
        for (ExpenseItem item : items) {
            if ((item.getInvoiceId() != null && item.getInvoiceId() > 0) || !trim(item.getInvoiceNo()).isEmpty()) {
                hasInvoice = true;
                break;
            }
        }
        if (!hasInvoice) {
            return hits;
        }
        BigDecimal invoiceAmount = nvl(claim.getInvoiceAmount());
        BigDecimal totalAmount = nvl(claim.getTotalAmount());
        if (invoiceAmount.subtract(totalAmount).abs().compareTo(AMOUNT_TOLERANCE) > 0) {
            hits.add(Draft.claim(claim.getId(),
                    "发票合计 " + invoiceAmount + " 元",
                    "报销明细合计 " + totalAmount + " 元",
                    "发票合计金额 " + invoiceAmount + " 元与报销明细合计金额 " + totalAmount + " 元差额超过 0.01 元"));
        }
        return hits;
    }

    private List<Draft> checkConfidence(List<ExpenseItem> items) {
        List<Draft> hits = new ArrayList<>();
        for (ExpenseItem item : items) {
            if (item.getInvoiceId() == null || item.getInvoiceId() <= 0) {
                continue;
            }
            BigDecimal confidence = nvl(item.getOcrConfidence());
            boolean ocrFailed = item.getOcrStatus() != null && item.getOcrStatus() != 2;
            if (confidence.compareTo(MIN_CONFIDENCE) < 0) {
                String no = trim(item.getInvoiceNo());
                String label = no.isEmpty() ? "发票#" + item.getInvoiceId() : "发票 " + no;
                String msg = ocrFailed
                        ? label + " 尚未识别成功（置信度 " + confidence + "%），请人工核对原件"
                        : label + " 识别置信度 " + confidence + "% 低于 80%，请人工核对原件";
                hits.add(Draft.item(item.getId(), "置信度 " + confidence + "%", ">= 80%", msg));
            }
        }
        return hits;
    }

    private List<Draft> checkInvoiceDate(List<ExpenseItem> items) {
        List<Draft> hits = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (ExpenseItem item : items) {
            if (item.getInvoiceDate() == null) {
                continue;
            }
            long days = ChronoUnit.DAYS.between(item.getInvoiceDate(), today);
            if (days > MAX_AGE_DAYS) {
                String no = trim(item.getInvoiceNo());
                String label = no.isEmpty() ? "发票#" + item.getInvoiceId() : "发票 " + no;
                hits.add(Draft.item(item.getId(), days + " 天", "<= 90 天",
                        label + " 开票日期距提交日期 " + days + " 天，超过 90 天时限"));
            }
        }
        return hits;
    }

    private RuleExecuteLog buildLog(String batchNo, Integer claimId, Rule rule, boolean hit, Draft draft) {
        RuleExecuteLog row = new RuleExecuteLog();
        row.setBatchNo(batchNo);
        row.setClaimId(claimId);
        row.setRuleId(rule.getId() == null ? 0 : rule.getId());
        row.setRuleCode(rule.getRuleCode());
        row.setRuleName(rule.getRuleName());
        row.setRuleVersion(rule.getVersion() == null ? 1 : rule.getVersion());
        row.setHitFlag(hit ? 1 : 0);
        row.setAction(hit && rule.getAction() != null ? rule.getAction() : 1);
        row.setRiskScore(hit && rule.getRiskScore() != null ? rule.getRiskScore() : 0);
        row.setTargetType(draft == null ? 1 : draft.targetType);
        row.setTargetId(draft == null ? claimId : draft.targetId);
        row.setActualValue(draft == null ? "" : truncate(draft.actualValue, 255));
        row.setExpectValue(draft == null ? "" : truncate(draft.expectValue, 255));
        row.setMessage(draft == null ? "" : truncate(draft.message, 500));
        row.setCostMs(0);
        return row;
    }

    private Rule defaultRule(String code) {
        Rule rule = new Rule();
        rule.setId(0);
        rule.setRuleCode(code);
        rule.setVersion(1);
        switch (code) {
            case "R001" -> {
                rule.setRuleName("发票重复报销校验");
                rule.setAction(3);
                rule.setRiskScore(50);
            }
            case "R002" -> {
                rule.setRuleName("发票与明细金额一致性校验");
                rule.setAction(3);
                rule.setRiskScore(40);
            }
            case "R003" -> {
                rule.setRuleName("发票识别置信度校验");
                rule.setAction(2);
                rule.setRiskScore(20);
            }
            default -> {
                rule.setRuleName("发票开具时限校验");
                rule.setAction(2);
                rule.setRiskScore(15);
            }
        }
        rule.setPriority(10);
        return rule;
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    @Data
    private static class Draft {
        private int targetType;
        private Integer targetId;
        private String actualValue;
        private String expectValue;
        private String message;

        static Draft claim(Integer claimId, String actual, String expect, String message) {
            return build(1, claimId, actual, expect, message);
        }

        static Draft item(Integer itemId, String actual, String expect, String message) {
            return build(2, itemId, actual, expect, message);
        }

        private static Draft build(int targetType, Integer targetId, String actual, String expect, String message) {
            Draft d = new Draft();
            d.targetType = targetType;
            d.targetId = targetId;
            d.actualValue = actual;
            d.expectValue = expect;
            d.message = message;
            return d;
        }
    }

    @Data
    public static class AuditOutcome {
        private Integer auditResult;
        private Integer riskLevel;
        private Integer riskScore;
        private Integer hitRuleCount;
        private String auditSummary;
        private Integer status;
    }
}
