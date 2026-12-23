package com.expense.service.rule.impl;

import com.expense.dict.claim.ClaimDict;
import com.expense.dict.common.DictUtils;
import com.expense.dict.rule.RuleDict;
import com.expense.dto.rule.RuleExecuteResult;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.claim.ExpenseItem;
import com.expense.entity.invoice.Invoice;
import com.expense.entity.rule.ExpenseStandard;
import com.expense.entity.rule.Rule;
import com.expense.entity.rule.RuleCondition;
import com.expense.entity.rule.RuleExecuteLog;
import com.expense.entity.system.User;
import com.expense.mapper.invoice.InvoiceMapper;
import com.expense.mapper.rule.ExpenseStandardMapper;
import com.expense.mapper.rule.RuleConditionMapper;
import com.expense.mapper.rule.RuleExecuteLogMapper;
import com.expense.mapper.rule.RuleMapper;
import com.expense.mapper.system.UserMapper;
import com.expense.service.rule.RuleEngineService;
import com.expense.utils.rule.CityLevelResolver;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 规则求值引擎：仅执行 rule_condition 可视化条件，expression 不参与求值。
 * <p>条件分组求值：同 group_no 为一组，组内按 sort_no 顺序用该行的 logic_type（1且/2或）与前一结果组合，
 * 组与组之间取「且」；所有启用规则对每个校验对象都写一条 rule_execute_log（命中与未命中均记录）。</p>
 */
@Service
public class RuleEngineServiceImpl implements RuleEngineService {

    private static final Log log = LogFactory.getLog(RuleEngineServiceImpl.class);
    private static final DateTimeFormatter BATCH_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    /** 比较值可引用上下文中的其它字段，如 item.occur_date、standard.limit_amount、claim_history.invoice_no */
    private static final Pattern REF_PATTERN = Pattern.compile("^(claim|item|invoice|standard|claim_history)\\.[a-z0-9_]+$");
    /** 相对日期：now - 90d / now + 7d */
    private static final Pattern NOW_OFFSET_PATTERN = Pattern.compile("^now\\s*([+-])\\s*(\\d+)d$");

    @Autowired
    private RuleMapper ruleMapper;
    @Autowired
    private RuleConditionMapper ruleConditionMapper;
    @Autowired
    private RuleExecuteLogMapper ruleExecuteLogMapper;
    @Autowired
    private InvoiceMapper invoiceMapper;
    @Autowired
    private ExpenseStandardMapper expenseStandardMapper;
    @Autowired
    private UserMapper userMapper;

    @Override
    public RuleExecuteResult execute(ExpenseClaim claim, List<ExpenseItem> items, List<Invoice> invoices) {
        List<ExpenseItem> safeItems = items == null ? Collections.emptyList() : items;
        List<Invoice> safeInvoices = invoices == null ? Collections.emptyList() : invoices;
        RuleExecuteResult result = new RuleExecuteResult();
        String batchNo = "RV" + LocalDateTime.now().format(BATCH_FMT)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
        result.setBatchNo(batchNo);

        // 每次提交重新生成日志，只保留最近一次提交的规则结果
        ruleExecuteLogMapper.deleteByClaimId(claim.getId());

        List<Rule> enabled = ruleMapper.selectEnabled();
        if (enabled == null || enabled.isEmpty()) {
            return result;
        }
        List<Rule> applicable = new ArrayList<>();
        List<Integer> ruleIds = new ArrayList<>();
        for (Rule rule : enabled) {
            int ruleClaimType = rule.getClaimType() == null ? 0 : rule.getClaimType();
            if (ruleClaimType != 0 && !Objects.equals(ruleClaimType, claim.getClaimType())) {
                continue;
            }
            applicable.add(rule);
            ruleIds.add(rule.getId());
        }
        if (applicable.isEmpty()) {
            return result;
        }

        Map<Integer, List<RuleCondition>> conditionMap = new HashMap<>();
        for (RuleCondition condition : ruleConditionMapper.selectByRuleIds(ruleIds)) {
            conditionMap.computeIfAbsent(condition.getRuleId(), k -> new ArrayList<>()).add(condition);
        }

        Map<String, Object> claimFields = buildClaimFields(claim, safeInvoices);
        List<String> historyInvoiceNos = invoiceMapper.selectUsedInvoiceNos(claim.getId());
        if (historyInvoiceNos == null) {
            historyInvoiceNos = new ArrayList<>();
        }
        String jobLevel = resolveJobLevel(claim);
        LocalDateTime executeTime = LocalDateTime.now();
        Set<String> blockedMessages = new LinkedHashSet<>();
        Set<String> warningMessages = new LinkedHashSet<>();

        for (Rule rule : applicable) {
            List<RuleCondition> conditions = conditionMap.get(rule.getId());
            if (conditions == null || conditions.isEmpty()) {
                continue;
            }
            try {
                Scope scope = resolveScope(conditions);
                boolean usesStandard = usesStandard(conditions);
                List<Target> targets = buildTargets(scope, claim, safeItems, safeInvoices,
                        claimFields, historyInvoiceNos, jobLevel, usesStandard);
                for (Target target : targets) {
                    long start = System.currentTimeMillis();
                    EvalOutcome outcome = evaluateRule(conditions, target.values);
                    int costMs = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - start);
                    RuleExecuteLog entity = buildLog(batchNo, claim, rule, target, outcome, costMs, executeTime);
                    ruleExecuteLogMapper.insert(entity);
                    if (outcome.hit) {
                        String alert = buildAlert(rule);
                        if (Objects.equals(rule.getAction(), RuleDict.RuleAction.BLOCK.getCode())) {
                            blockedMessages.add(alert);
                        } else if (Objects.equals(rule.getAction(), RuleDict.RuleAction.WARN.getCode())) {
                            warningMessages.add(alert);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("规则执行异常：claimId=" + claim.getId() + "，ruleCode=" + rule.getRuleCode()
                        + "，" + e.getMessage());
            }
        }
        result.setBlockedMessages(new ArrayList<>(blockedMessages));
        result.setWarningMessages(new ArrayList<>(warningMessages));
        log.info("规则引擎执行完成：claimId=" + claim.getId() + "，batchNo=" + batchNo
                + "，规则数=" + applicable.size() + "，拦截=" + blockedMessages.size()
                + "，警告=" + warningMessages.size());
        return result;
    }

    /* ------------------------------ 上下文构建 ------------------------------ */

    private enum Scope { CLAIM, ITEM, INVOICE, ITEM_INVOICE }

    private static final class Target {
        private final int targetType;
        private final int targetId;
        private final Map<String, Object> values;

        private Target(int targetType, int targetId, Map<String, Object> values) {
            this.targetType = targetType;
            this.targetId = targetId;
            this.values = values;
        }
    }

    private Scope resolveScope(List<RuleCondition> conditions) {
        boolean hasItem = false;
        boolean hasInvoice = false;
        for (RuleCondition c : conditions) {
            String field = trim(c.getFieldName());
            String value = trim(c.getFieldValue());
            if (isItemField(field) || isItemField(value)) {
                hasItem = true;
            }
            if (isInvoiceField(field) || isInvoiceField(value)) {
                hasInvoice = true;
            }
        }
        if (hasItem && hasInvoice) {
            return Scope.ITEM_INVOICE;
        }
        if (hasItem) {
            return Scope.ITEM;
        }
        if (hasInvoice) {
            return Scope.INVOICE;
        }
        return Scope.CLAIM;
    }

    private boolean usesStandard(List<RuleCondition> conditions) {
        for (RuleCondition c : conditions) {
            if (isStandardField(trim(c.getFieldName())) || isStandardField(trim(c.getFieldValue()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isItemField(String s) {
        return s.startsWith("item.");
    }

    private static boolean isInvoiceField(String s) {
        return s.startsWith("invoice.");
    }

    private static boolean isStandardField(String s) {
        return s.startsWith("standard.");
    }

    private Map<String, Object> buildClaimFields(ExpenseClaim claim, List<Invoice> invoices) {
        Map<String, Object> m = new HashMap<>();
        m.put("claim.id", claim.getId());
        m.put("claim.claim_no", claim.getClaimNo());
        m.put("claim.claim_type", claim.getClaimType());
        m.put("claim.total_amount", claim.getTotalAmount());
        m.put("claim.invoice_amount", claim.getInvoiceAmount());
        m.put("claim.invoice_count", claim.getInvoiceCount() == null ? invoices.size() : claim.getInvoiceCount());
        m.put("claim.same_day_serial_count", maxSameDaySerialCount(invoices));
        return m;
    }

    private Map<String, Object> buildItemFields(ExpenseItem item) {
        Map<String, Object> m = new HashMap<>();
        m.put("item.id", item.getId());
        m.put("item.item_no", item.getItemNo());
        m.put("item.expense_type", item.getExpenseType());
        m.put("item.occur_date", item.getOccurDate());
        m.put("item.amount", item.getAmount());
        m.put("item.tax_amount", item.getTaxAmount());
        m.put("item.city", item.getCity());
        m.put("item.description", item.getDescription());
        return m;
    }

    private Map<String, Object> buildInvoiceFields(Invoice invoice) {
        Map<String, Object> m = new HashMap<>();
        m.put("invoice.id", invoice.getId());
        m.put("invoice.claim_id", invoice.getClaimId());
        m.put("invoice.invoice_no", invoice.getInvoiceNo());
        m.put("invoice.invoice_type", invoice.getInvoiceType());
        m.put("invoice.invoice_date", invoice.getInvoiceDate());
        m.put("invoice.verify_status", invoice.getVerifyStatus());
        m.put("invoice.ocr_status", invoice.getOcrStatus());
        m.put("invoice.duplicate_flag", invoice.getDuplicateFlag());
        return m;
    }

    private void putStandardFields(Map<String, Object> values, ExpenseStandard standard) {
        if (standard == null) {
            return;
        }
        // 按实报销不设限额，不绑定标准字段，条件中的标准限额无法解析 → 规则不命中
        if (standard.getLimitUnit() != null
                && standard.getLimitUnit() == ClaimDict.LimitUnit.ACTUAL.getCode()) {
            return;
        }
        values.put("standard.id", standard.getId());
        values.put("standard.standard_code", standard.getStandardCode());
        values.put("standard.standard_name", standard.getStandardName());
        values.put("standard.claim_type", standard.getClaimType());
        values.put("standard.expense_type", standard.getExpenseType());
        values.put("standard.job_level", standard.getJobLevel());
        values.put("standard.city_level", standard.getCityLevel());
        values.put("standard.limit_amount", standard.getLimitAmount());
        values.put("standard.limit_unit", standard.getLimitUnit());
        values.put("standard.exceed_ratio", standard.getExceedRatio());
        values.put("standard.effective_date", standard.getEffectiveDate());
        values.put("standard.expire_date", standard.getExpireDate());
    }

    private List<Target> buildTargets(Scope scope, ExpenseClaim claim, List<ExpenseItem> items,
                                      List<Invoice> invoices, Map<String, Object> claimFields,
                                      List<String> historyInvoiceNos, String jobLevel, boolean usesStandard) {
        List<Target> targets = new ArrayList<>();
        int claimTarget = RuleDict.TargetType.CLAIM.getCode();
        int itemTarget = RuleDict.TargetType.ITEM.getCode();
        int invoiceTarget = RuleDict.TargetType.INVOICE.getCode();
        if (scope == Scope.CLAIM) {
            Map<String, Object> values = new HashMap<>(claimFields);
            values.put("claim_history.invoice_no", historyInvoiceNos);
            targets.add(new Target(claimTarget, claim.getId() == null ? 0 : claim.getId(), values));
            return targets;
        }
        if (scope == Scope.ITEM) {
            for (ExpenseItem item : items) {
                Map<String, Object> values = new HashMap<>(claimFields);
                values.put("claim_history.invoice_no", historyInvoiceNos);
                values.putAll(buildItemFields(item));
                if (usesStandard) {
                    putStandardFields(values, matchStandard(claim, item, jobLevel));
                }
                targets.add(new Target(itemTarget, item.getId() == null ? 0 : item.getId(), values));
            }
            return targets;
        }
        if (scope == Scope.INVOICE) {
            for (Invoice invoice : invoices) {
                Map<String, Object> values = new HashMap<>(claimFields);
                values.put("claim_history.invoice_no", historyInvoiceNos);
                values.putAll(buildInvoiceFields(invoice));
                targets.add(new Target(invoiceTarget, invoice.getId() == null ? 0 : invoice.getId(), values));
            }
            return targets;
        }
        // 规则同时涉及明细与发票字段：按 明细 × 发票 组合逐对求值
        for (ExpenseItem item : items) {
            Map<String, Object> itemValues = buildItemFields(item);
            Map<String, Object> standardValues = new HashMap<>();
            if (usesStandard) {
                putStandardFields(standardValues, matchStandard(claim, item, jobLevel));
            }
            for (Invoice invoice : invoices) {
                Map<String, Object> values = new HashMap<>(claimFields);
                values.put("claim_history.invoice_no", historyInvoiceNos);
                values.putAll(itemValues);
                values.putAll(buildInvoiceFields(invoice));
                values.putAll(standardValues);
                targets.add(new Target(itemTarget, item.getId() == null ? 0 : item.getId(), values));
            }
        }
        return targets;
    }

    private ExpenseStandard matchStandard(ExpenseClaim claim, ExpenseItem item, String jobLevel) {
        try {
            Integer cityLevel = CityLevelResolver.resolve(item.getCity());
            return expenseStandardMapper.match(claim.getClaimType(), item.getExpenseType(), jobLevel, cityLevel);
        } catch (Exception e) {
            log.warn("费用标准匹配失败：claimId=" + claim.getId() + "，itemId=" + item.getId()
                    + "，" + e.getMessage());
            return null;
        }
    }

    private String resolveJobLevel(ExpenseClaim claim) {
        if (claim.getApplicantId() == null) {
            return null;
        }
        try {
            User applicant = userMapper.findById(claim.getApplicantId());
            if (applicant == null || applicant.getJobLevel() == null || applicant.getJobLevel().isBlank()) {
                return null;
            }
            return applicant.getJobLevel().trim();
        } catch (Exception e) {
            log.warn("查询申请人职级失败：userId=" + claim.getApplicantId() + "，" + e.getMessage());
            return null;
        }
    }

    /** 同一开票日期内发票号码最长连号张数（发票号码须为纯数字） */
    private int maxSameDaySerialCount(List<Invoice> invoices) {
        Map<LocalDate, Set<BigInteger>> byDate = new HashMap<>();
        for (Invoice invoice : invoices) {
            LocalDate date = invoice.getInvoiceDate();
            String no = trim(invoice.getInvoiceNo());
            if (date == null || no.isEmpty() || !no.matches("\\d+")) {
                continue;
            }
            byDate.computeIfAbsent(date, k -> new HashSet<>()).add(new BigInteger(no));
        }
        int max = 0;
        for (Set<BigInteger> numbers : byDate.values()) {
            List<BigInteger> sorted = new ArrayList<>(numbers);
            Collections.sort(sorted);
            int run = 1;
            max = Math.max(max, 1);
            for (int i = 1; i < sorted.size(); i++) {
                if (sorted.get(i).subtract(sorted.get(i - 1)).equals(BigInteger.ONE)) {
                    run++;
                } else {
                    run = 1;
                }
                max = Math.max(max, run);
            }
        }
        return max;
    }

    /* ------------------------------ 条件求值 ------------------------------ */

    private static final class CondTrace {
        private RuleCondition condition;
        private Object subject;
        private Object expected;
        private boolean result;
        private String unresolvedReason;
    }

    private static final class EvalOutcome {
        private final boolean hit;
        private final CondTrace witness;

        private EvalOutcome(boolean hit, CondTrace witness) {
            this.hit = hit;
            this.witness = witness;
        }
    }

    private static final class ResolvedValue {
        private final Object value;
        private final boolean unresolved;
        private final String reason;

        private ResolvedValue(Object value, boolean unresolved, String reason) {
            this.value = value;
            this.unresolved = unresolved;
            this.reason = reason;
        }

        private static ResolvedValue ok(Object value) {
            return new ResolvedValue(value, false, null);
        }

        private static ResolvedValue fail(String reason) {
            return new ResolvedValue(null, true, reason);
        }
    }

    private EvalOutcome evaluateRule(List<RuleCondition> conditions, Map<String, Object> values) {
        Map<Integer, List<RuleCondition>> groups = new LinkedHashMap<>();
        for (RuleCondition condition : conditions) {
            int groupNo = condition.getGroupNo() == null ? 1 : condition.getGroupNo();
            groups.computeIfAbsent(groupNo, k -> new ArrayList<>()).add(condition);
        }
        boolean overall = true;
        List<CondTrace> traces = new ArrayList<>();
        for (List<RuleCondition> group : groups.values()) {
            boolean groupResult = false;
            boolean first = true;
            for (RuleCondition condition : group) {
                CondTrace trace = evalCondition(condition, values);
                traces.add(trace);
                if (first) {
                    groupResult = trace.result;
                    first = false;
                } else {
                    boolean or = condition.getLogicType() != null
                            && condition.getLogicType() == RuleDict.LogicType.OR.getCode();
                    groupResult = or ? (groupResult || trace.result) : (groupResult && trace.result);
                }
            }
            overall = overall && groupResult;
        }
        return new EvalOutcome(overall, pickWitness(traces, overall));
    }

    /** 命中取最后一条已解析的条件作展示，未命中取第一条未通过或已解析的条件 */
    private CondTrace pickWitness(List<CondTrace> traces, boolean hit) {
        if (traces.isEmpty()) {
            return null;
        }
        if (hit) {
            for (int i = traces.size() - 1; i >= 0; i--) {
                CondTrace t = traces.get(i);
                if (t.unresolvedReason == null) {
                    return t;
                }
            }
            return traces.get(traces.size() - 1);
        }
        for (CondTrace t : traces) {
            if (t.unresolvedReason == null && !t.result) {
                return t;
            }
        }
        for (CondTrace t : traces) {
            if (t.unresolvedReason != null) {
                return t;
            }
        }
        return traces.get(0);
    }

    private CondTrace evalCondition(RuleCondition condition, Map<String, Object> values) {
        CondTrace trace = new CondTrace();
        trace.condition = condition;
        String fieldName = trim(condition.getFieldName());
        String operator = trim(condition.getOperator()).isEmpty() ? "eq" : trim(condition.getOperator());
        if (!values.containsKey(fieldName)) {
            trace.unresolvedReason = unresolvedReasonFor(fieldName);
            return trace;
        }
        Object subject = values.get(fieldName);
        trace.subject = subject;
        if (RuleDict.RuleOperator.NOT_NULL.getCode().equals(operator)) {
            trace.result = subject != null && !(subject instanceof String s && s.isBlank());
            return trace;
        }
        ResolvedValue expected = resolveExpected(condition, operator, valueTypeOf(condition), values);
        if (expected.unresolved) {
            trace.unresolvedReason = expected.reason;
            return trace;
        }
        trace.expected = expected.value;
        if (subject == null) {
            trace.unresolvedReason = "实际值为空";
            return trace;
        }
        try {
            trace.result = compare(operator, subject, expected.value);
        } catch (Exception e) {
            trace.result = false;
            trace.unresolvedReason = e.getMessage() == null ? "比较失败" : e.getMessage();
        }
        return trace;
    }

    private ResolvedValue resolveExpected(RuleCondition condition, String operator, int valueType,
                                          Map<String, Object> values) {
        String raw = trim(condition.getFieldValue());
        if (RuleDict.RuleOperator.BETWEEN.getCode().equals(operator)) {
            String[] parts = raw.split(",");
            if (parts.length != 2) {
                return ResolvedValue.fail("介于比较值需为 2 个，逗号分隔");
            }
            ResolvedValue first = resolveSingle(parts[0].trim(), valueType, values);
            if (first.unresolved) {
                return first;
            }
            ResolvedValue second = resolveSingle(parts[1].trim(), valueType, values);
            if (second.unresolved) {
                return second;
            }
            List<Object> range = new ArrayList<>();
            range.add(first.value);
            range.add(second.value);
            return ResolvedValue.ok(range);
        }
        if (RuleDict.RuleOperator.IN.getCode().equals(operator)
                || RuleDict.RuleOperator.NOT_IN.getCode().equals(operator)) {
            if (REF_PATTERN.matcher(raw).matches()) {
                if (!values.containsKey(raw)) {
                    return ResolvedValue.fail(unresolvedReasonFor(raw));
                }
                Object value = values.get(raw);
                if (value instanceof Collection<?> collection) {
                    return ResolvedValue.ok(new ArrayList<>(collection));
                }
                return ResolvedValue.fail("字段 " + raw + " 不是集合");
            }
            String[] parts = raw.split(",");
            List<Object> list = new ArrayList<>();
            for (String part : parts) {
                ResolvedValue item = resolveSingle(part.trim(), valueType, values);
                if (item.unresolved) {
                    return item;
                }
                list.add(item.value);
            }
            return ResolvedValue.ok(list);
        }
        return resolveSingle(raw, valueType, values);
    }

    private ResolvedValue resolveSingle(String raw, int valueType, Map<String, Object> values) {
        if (raw.isEmpty()) {
            return ResolvedValue.fail("比较值为空");
        }
        if ("now".equals(raw)) {
            return ResolvedValue.ok(LocalDate.now());
        }
        Matcher matcher = NOW_OFFSET_PATTERN.matcher(raw);
        if (matcher.matches()) {
            int days = Integer.parseInt(matcher.group(2));
            LocalDate now = LocalDate.now();
            return ResolvedValue.ok("+".equals(matcher.group(1)) ? now.plusDays(days) : now.minusDays(days));
        }
        if (REF_PATTERN.matcher(raw).matches()) {
            if (!values.containsKey(raw)) {
                return ResolvedValue.fail(unresolvedReasonFor(raw));
            }
            Object value = values.get(raw);
            if (value == null) {
                return ResolvedValue.fail("字段 " + raw + " 为空");
            }
            return ResolvedValue.ok(value);
        }
        try {
            if (valueType == RuleDict.ValueType.NUMBER.getCode()) {
                return ResolvedValue.ok(new BigDecimal(raw));
            }
            if (valueType == RuleDict.ValueType.DATE.getCode()) {
                return ResolvedValue.ok(LocalDate.parse(raw));
            }
            if (valueType == RuleDict.ValueType.ENUM.getCode()) {
                try {
                    return ResolvedValue.ok(new BigDecimal(raw));
                } catch (NumberFormatException e) {
                    return ResolvedValue.ok(raw);
                }
            }
            return ResolvedValue.ok(raw);
        } catch (Exception e) {
            return ResolvedValue.fail("比较值格式不正确：" + raw);
        }
    }

    private int valueTypeOf(RuleCondition condition) {
        return condition.getValueType() == null ? RuleDict.ValueType.NUMBER.getCode() : condition.getValueType();
    }

    private boolean compare(String operator, Object subject, Object expected) {
        if (RuleDict.RuleOperator.EQ.getCode().equals(operator)) {
            return compareValues(subject, expected) == 0;
        }
        if (RuleDict.RuleOperator.NE.getCode().equals(operator)) {
            return compareValues(subject, expected) != 0;
        }
        if (RuleDict.RuleOperator.GT.getCode().equals(operator)) {
            return compareValues(subject, expected) > 0;
        }
        if (RuleDict.RuleOperator.GE.getCode().equals(operator)) {
            return compareValues(subject, expected) >= 0;
        }
        if (RuleDict.RuleOperator.LT.getCode().equals(operator)) {
            return compareValues(subject, expected) < 0;
        }
        if (RuleDict.RuleOperator.LE.getCode().equals(operator)) {
            return compareValues(subject, expected) <= 0;
        }
        if (RuleDict.RuleOperator.CONTAINS.getCode().equals(operator)) {
            return String.valueOf(subject).contains(String.valueOf(expected));
        }
        if (RuleDict.RuleOperator.IN.getCode().equals(operator)) {
            return containsValue(expected, subject);
        }
        if (RuleDict.RuleOperator.NOT_IN.getCode().equals(operator)) {
            return !containsValue(expected, subject);
        }
        if (RuleDict.RuleOperator.BETWEEN.getCode().equals(operator)) {
            if (!(expected instanceof List<?> range) || range.size() != 2) {
                throw new IllegalArgumentException("介于比较值格式不正确");
            }
            return compareValues(subject, range.get(0)) >= 0 && compareValues(subject, range.get(1)) <= 0;
        }
        throw new IllegalArgumentException("不支持的运算符：" + operator);
    }

    private boolean containsValue(Object expected, Object subject) {
        if (!(expected instanceof Collection<?> collection)) {
            throw new IllegalArgumentException("包含于比较值不是集合");
        }
        for (Object item : collection) {
            try {
                if (compareValues(item, subject) == 0) {
                    return true;
                }
            } catch (Exception ignored) {
                // 类型不一致视为不包含
            }
        }
        return false;
    }

    private int compareValues(Object left, Object right) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("空值无法比较");
        }
        if (left instanceof Number || right instanceof Number) {
            return toBigDecimal(left).compareTo(toBigDecimal(right));
        }
        if (left instanceof LocalDate || right instanceof LocalDate) {
            return toLocalDate(left).compareTo(toLocalDate(right));
        }
        return String.valueOf(left).compareTo(String.valueOf(right));
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("类型不匹配，无法按数字比较");
        }
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        try {
            return LocalDate.parse(String.valueOf(value).trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("类型不匹配，无法按日期比较");
        }
    }

    private String unresolvedReasonFor(String fieldName) {
        if (fieldName.startsWith("standard.")) {
            return "未匹配到费用标准或不限额";
        }
        if (fieldName.startsWith("claim_history.")) {
            return "历史报销上下文不可用";
        }
        return "字段 " + fieldName + " 无可用值";
    }

    /* ------------------------------ 日志构建 ------------------------------ */

    private RuleExecuteLog buildLog(String batchNo, ExpenseClaim claim, Rule rule, Target target,
                                    EvalOutcome outcome, int costMs, LocalDateTime executeTime) {
        boolean hit = outcome.hit;
        RuleExecuteLog entity = new RuleExecuteLog();
        entity.setBatchNo(batchNo);
        entity.setClaimId(claim.getId());
        entity.setRuleId(rule.getId());
        entity.setRuleCode(rule.getRuleCode());
        entity.setRuleName(rule.getRuleName());
        entity.setRuleVersion(rule.getVersion() == null ? 1 : rule.getVersion());
        entity.setHitFlag(hit ? RuleDict.HitFlag.HIT.getCode() : RuleDict.HitFlag.MISS.getCode());
        entity.setAction(rule.getAction());
        entity.setRiskScore(hit && rule.getRiskScore() != null ? rule.getRiskScore() : 0);
        entity.setTargetType(target.targetType);
        entity.setTargetId(target.targetId);

        String actual = "";
        String expect = "";
        CondTrace witness = outcome.witness;
        if (witness != null) {
            if (witness.condition != null) {
                actual = trim(witness.condition.getFieldName()).isEmpty()
                        ? "-" : trim(witness.condition.getFieldName()) + "=" + formatValue(witness.subject);
            }
            if (witness.unresolvedReason != null) {
                expect = witness.unresolvedReason;
            } else if (witness.condition != null) {
                String operatorLabel = DictUtils.label(RuleDict.RuleOperator.class,
                        trim(witness.condition.getOperator()));
                expect = operatorLabel + " " + formatValue(witness.expected);
            }
        }
        entity.setActualValue(truncate(actual, 255));
        entity.setExpectValue(truncate(expect, 255));
        String description = trim(rule.getDescription());
        String message = hit
                ? (description.isEmpty() ? "命中规则「" + rule.getRuleName() + "」" : description)
                : "未命中";
        entity.setMessage(truncate(message, 500));
        entity.setCostMs(costMs);
        entity.setExecuteTime(executeTime);
        return entity;
    }

    private String buildAlert(Rule rule) {
        String description = trim(rule.getDescription());
        return rule.getRuleName() + "：" + (description.isEmpty() ? "命中规则" : description);
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.stripTrailingZeros().toPlainString();
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        if (value instanceof Collection<?> collection) {
            if (collection.isEmpty()) {
                return "[]";
            }
            String joined = collection.stream()
                    .map(RuleEngineServiceImpl::formatValue)
                    .collect(Collectors.joining(","));
            return "[" + joined + "]";
        }
        return String.valueOf(value);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
