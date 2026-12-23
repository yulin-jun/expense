package com.expense.dto.rule;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 新建 / 修改规则请求 */
@Data
public class RuleSaveRequest {
    private String ruleCode;
    private String ruleName;
    private Integer ruleCategory;
    private Integer claimType = 0;
    private String expression;
    private String conditionJson;
    private String fieldScope;
    private BigDecimal thresholdAmount;
    private String thresholdValue;
    private Integer action;
    private Integer riskScore;
    private Integer priority;
    private Integer status;
    private String description;
    /** 可视化条件明细，全量覆盖保存 */
    private List<RuleConditionRequest> conditions = new ArrayList<>();
}
