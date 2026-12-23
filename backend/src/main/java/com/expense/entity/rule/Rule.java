package com.expense.entity.rule;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * 审核规则表 rule
 * <p>expression 存可执行表达式（SpEL/QLExpress），conditionJson 存前端可视化配置；
 * 引擎优先解析 conditionJson 执行，复杂规则回落到 expression。</p>
 * <p>action 决定命中处置：1通过 2警告（可继续人工审批） 3拦截（直接驳回）。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Rule extends BaseEntity {

    /** 规则编码，如 R001 */
    private String ruleCode;

    /** 规则名称 */
    private String ruleName;

    /** 规则分类：1发票合规 2费用标准 3重复报销 4预算控制 5时限合规 6其他 */
    private Integer ruleCategory;

    /** 适用报销类型：0全部，其余同 ExpenseClaim.claimType */
    private Integer claimType;

    /** 可执行表达式（SpEL），复杂规则使用 */
    private String expression;

    /** 可视化条件JSON，如 {"logic":"AND","items":[...]} */
    private String conditionJson;

    /** 规则涉及字段清单，用于前端展示与动态表单 */
    private String fieldScope;

    /** 阈值金额（金额类规则） */
    private BigDecimal thresholdAmount;

    /** 阈值（天数/张数/置信度等非金额阈值） */
    private String thresholdValue;

    /** 命中动作：1通过 2警告 3拦截 */
    private Integer action;

    /** 命中后风险分值 */
    private Integer riskScore;

    /** 执行优先级，值小者优先 */
    private Integer priority;

    /** 规则版本号，修改后自增便于追溯 */
    private Integer version;

    /** 状态：0启用 1停用 */
    private Integer status;

    /** 规则说明/业务依据 */
    private String description;
}
