package com.expense.entity.rule;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 规则执行日志表 rule_execute_log
 * <p>一次机审对每条规则写一行（命中与否均记录），支撑"为什么被拦截"的可解释性展示
 * 与规则命中率统计。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class RuleExecuteLog extends BaseEntity {

    /** 本次机审批次号 */
    private String batchNo;

    /** 报销单ID */
    private Integer claimId;

    /** 规则ID */
    private Integer ruleId;

    /** 规则编码快照 */
    private String ruleCode;

    /** 规则名称快照 */
    private String ruleName;

    /** 规则版本快照 */
    private Integer ruleVersion;

    /** 是否命中：0未命中 1命中 */
    private Integer hitFlag;

    /** 命中动作：1通过 2警告 3拦截 */
    private Integer action;

    /** 本条命中计分 */
    private Integer riskScore;

    /** 校验对象：1报销单 2明细行 3发票 */
    private Integer targetType;

    /** 校验对象ID（明细行ID或发票ID） */
    private Integer targetId;

    /** 实际值，如"实际住宿 780" */
    private String actualValue;

    /** 期望值，如"标准限额 600" */
    private String expectValue;

    /** 提示信息，直接展示给报销人与审批人 */
    private String message;

    /** 单条规则执行耗时(毫秒) */
    private Integer costMs;

    /** 执行时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime executeTime;
}
