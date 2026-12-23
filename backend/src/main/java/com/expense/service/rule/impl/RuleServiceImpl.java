package com.expense.service.rule.impl;

import com.expense.dict.claim.ClaimDict;
import com.expense.dict.common.CommonDict;
import com.expense.dict.common.DictUtils;
import com.expense.dict.rule.RuleDict;
import com.expense.dto.common.PageResult;
import com.expense.dto.rule.RuleConditionRequest;
import com.expense.dto.rule.RuleLogQuery;
import com.expense.dto.rule.RuleLogVo;
import com.expense.dto.rule.RuleQuery;
import com.expense.dto.rule.RuleSaveRequest;
import com.expense.dto.rule.RuleVo;
import com.expense.entity.rule.Rule;
import com.expense.entity.rule.RuleCondition;
import com.expense.mapper.rule.RuleConditionMapper;
import com.expense.mapper.rule.RuleExecuteLogMapper;
import com.expense.mapper.rule.RuleMapper;
import com.expense.service.rule.RuleService;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class RuleServiceImpl implements RuleService {

    private static final Log log = LogFactory.getLog(RuleServiceImpl.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,32}$");

    @Autowired
    private RuleMapper ruleMapper;
    @Autowired
    private RuleConditionMapper ruleConditionMapper;
    @Autowired
    private RuleExecuteLogMapper ruleExecuteLogMapper;

    @Override
    public PageResult<Rule> page(RuleQuery query) {
        RuleQuery q = query == null ? new RuleQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        String ruleCode = blankToNull(q.getRuleCode());
        String ruleName = blankToNull(q.getRuleName());

        long total = ruleMapper.count(ruleCode, ruleName, q.getRuleCategory(), q.getStatus());
        List<Rule> records = total == 0 ? new ArrayList<>()
                : ruleMapper.page(ruleCode, ruleName, q.getRuleCategory(), q.getStatus(),
                (pageNum - 1) * pageSize, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public RuleVo detail(Integer id) {
        Rule rule = requireRule(id);
        RuleVo vo = new RuleVo();
        BeanUtils.copyProperties(rule, vo);
        vo.setConditions(ruleConditionMapper.selectByRuleId(id));
        return vo;
    }

    @Override
    @Transactional
    public Rule create(RuleSaveRequest req) {
        validateConditionsPresent(req);
        Rule rule = new Rule();
        fill(rule, req, null);
        rule.setVersion(1);
        ruleMapper.insert(rule);
        saveConditions(rule.getId(), req.getConditions());
        log.info("新建规则：id=" + rule.getId() + "，code=" + rule.getRuleCode()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
        return rule;
    }

    @Override
    @Transactional
    public void update(Integer id, RuleSaveRequest req) {
        validateConditionsPresent(req);
        Rule existing = requireRule(id);
        fill(existing, req, id);
        int version = existing.getVersion() == null ? 1 : existing.getVersion();
        existing.setVersion(version + 1);
        ruleMapper.update(existing);
        ruleConditionMapper.logicalDeleteByRuleId(id);
        saveConditions(id, req.getConditions());
        log.info("修改规则：id=" + id + "，code=" + existing.getRuleCode()
                + "，version=" + existing.getVersion() + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public void updateStatus(Integer id, Integer status) {
        Rule existing = requireRule(id);
        if (!DictUtils.valid(CommonDict.EnableStatus.class, status)) {
            throw new IllegalArgumentException("状态值只能为 0（启用）或 1（停用）");
        }
        ruleMapper.updateStatus(id, status);
        log.info("更新规则状态：id=" + id + "，code=" + existing.getRuleCode() + "，status=" + status
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public PageResult<RuleLogVo> pageLogs(RuleLogQuery query) {
        RuleLogQuery q = query == null ? new RuleLogQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        String keyword = blankToNull(q.getKeyword());

        long total = ruleExecuteLogMapper.count(keyword, q.getHitFlag(), q.getAction());
        List<RuleLogVo> records = total == 0 ? new ArrayList<>()
                : ruleExecuteLogMapper.page(keyword, q.getHitFlag(), q.getAction(),
                (pageNum - 1) * pageSize, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public List<RuleLogVo> listLogsByClaim(Integer claimId) {
        if (claimId == null) {
            return new ArrayList<>();
        }
        return ruleExecuteLogMapper.selectVoByClaimId(claimId);
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    private Rule requireRule(Integer id) {
        Rule rule = id == null ? null : ruleMapper.findById(id);
        if (rule == null) {
            throw new IllegalArgumentException("规则不存在");
        }
        return rule;
    }

    /** 规则求值仅按可视化条件执行，保存时要求至少配置一条条件 */
    private void validateConditionsPresent(RuleSaveRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        boolean hasCondition = req.getConditions() != null
                && req.getConditions().stream().anyMatch(Objects::nonNull);
        if (!hasCondition) {
            throw new IllegalArgumentException("请至少配置一条可视化条件（规则求值仅按可视化条件执行）");
        }
    }

    private void fill(Rule rule, RuleSaveRequest req, Integer excludeId) {
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String ruleCode = trim(req.getRuleCode());
        if (!CODE_PATTERN.matcher(ruleCode).matches()) {
            throw new IllegalArgumentException("规则编码需为 2 ~ 32 位字母、数字、下划线或短横线");
        }
        Integer sameId = ruleMapper.findIdByCode(ruleCode);
        if (sameId != null && !sameId.equals(excludeId)) {
            throw new IllegalArgumentException("规则编码已存在（含已删除规则）");
        }

        String ruleName = trim(req.getRuleName());
        if (ruleName.isEmpty()) {
            throw new IllegalArgumentException("请填写规则名称");
        }
        if (ruleName.length() > 64) {
            throw new IllegalArgumentException("规则名称不能超过 64 个字符");
        }
        if (!DictUtils.valid(RuleDict.RuleCategory.class, req.getRuleCategory())) {
            throw new IllegalArgumentException("规则分类不合法");
        }
        int claimType = req.getClaimType() == null ? 0 : req.getClaimType();
        if (claimType != 0 && !DictUtils.valid(ClaimDict.ClaimType.class, claimType)) {
            throw new IllegalArgumentException("适用报销类型不合法");
        }
        if (!DictUtils.valid(RuleDict.RuleAction.class, req.getAction())) {
            throw new IllegalArgumentException("命中动作不合法");
        }
        int riskScore = req.getRiskScore() == null ? 0 : req.getRiskScore();
        if (riskScore < 0 || riskScore > 1000) {
            throw new IllegalArgumentException("风险分值需在 0 ~ 1000 之间");
        }
        int priority = req.getPriority() == null ? 100 : req.getPriority();
        if (priority < 0) {
            throw new IllegalArgumentException("优先级不能小于 0");
        }
        int status = req.getStatus() == null ? 0 : req.getStatus();
        if (status != 0 && status != 1) {
            throw new IllegalArgumentException("状态值只能为 0（启用）或 1（停用）");
        }
        BigDecimal thresholdAmount = req.getThresholdAmount() == null ? BigDecimal.ZERO : req.getThresholdAmount();
        if (thresholdAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("阈值金额不能小于 0");
        }
        String thresholdValue = trim(req.getThresholdValue());
        if (thresholdValue.length() > 64) {
            throw new IllegalArgumentException("非金额阈值不能超过 64 个字符");
        }
        String fieldScope = trim(req.getFieldScope());
        if (fieldScope.length() > 255) {
            throw new IllegalArgumentException("涉及字段清单不能超过 255 个字符");
        }
        String description = trim(req.getDescription());
        if (description.length() > 500) {
            throw new IllegalArgumentException("规则说明不能超过 500 个字符");
        }

        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        rule.setRuleCategory(req.getRuleCategory());
        rule.setClaimType(claimType);
        rule.setExpression(blankToNull(req.getExpression()));
        rule.setConditionJson(blankToNull(req.getConditionJson()));
        rule.setFieldScope(fieldScope);
        rule.setThresholdAmount(thresholdAmount);
        rule.setThresholdValue(thresholdValue);
        rule.setAction(req.getAction());
        rule.setRiskScore(riskScore);
        rule.setPriority(priority);
        rule.setStatus(status);
        rule.setDescription(description);
    }

    private void saveConditions(Integer ruleId, List<RuleConditionRequest> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return;
        }
        int index = 0;
        for (RuleConditionRequest req : conditions) {
            index++;
            if (req == null) {
                continue;
            }
            String fieldName = trim(req.getFieldName());
            if (fieldName.isEmpty()) {
                throw new IllegalArgumentException("第 " + index + " 条条件的字段名不能为空");
            }
            if (fieldName.length() > 64) {
                throw new IllegalArgumentException("第 " + index + " 条条件的字段名不能超过 64 个字符");
            }
            String operator = trim(req.getOperator());
            if (!DictUtils.valid(RuleDict.RuleOperator.class, operator)) {
                throw new IllegalArgumentException("第 " + index + " 条条件的运算符不合法：" + operator);
            }
            int valueType = req.getValueType() == null ? 1 : req.getValueType();
            if (!DictUtils.valid(RuleDict.ValueType.class, valueType)) {
                throw new IllegalArgumentException("第 " + index + " 条条件的值类型不合法");
            }
            int logicType = req.getLogicType() == null ? 1 : req.getLogicType();
            if (!DictUtils.valid(RuleDict.LogicType.class, logicType)) {
                throw new IllegalArgumentException("第 " + index + " 条条件的组内逻辑不合法");
            }
            int groupNo = req.getGroupNo() == null ? 1 : req.getGroupNo();
            if (groupNo < 1) {
                throw new IllegalArgumentException("第 " + index + " 条条件的条件组序号需大于 0");
            }
            String fieldValue = trim(req.getFieldValue());
            if (!"not_null".equals(operator) && fieldValue.isEmpty()) {
                throw new IllegalArgumentException("第 " + index + " 条条件需要填写比较值");
            }
            if (fieldValue.length() > 255) {
                throw new IllegalArgumentException("第 " + index + " 条条件的比较值不能超过 255 个字符");
            }
            String fieldLabel = trim(req.getFieldLabel());
            if (fieldLabel.length() > 64) {
                throw new IllegalArgumentException("第 " + index + " 条条件的字段中文名不能超过 64 个字符");
            }

            RuleCondition condition = new RuleCondition();
            condition.setRuleId(ruleId);
            condition.setGroupNo(groupNo);
            condition.setFieldName(fieldName);
            condition.setFieldLabel(fieldLabel);
            condition.setOperator(operator);
            condition.setFieldValue(fieldValue);
            condition.setValueType(valueType);
            condition.setLogicType(logicType);
            condition.setSortNo(req.getSortNo() == null ? index : req.getSortNo());
            ruleConditionMapper.insert(condition);
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
