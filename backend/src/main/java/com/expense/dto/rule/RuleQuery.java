package com.expense.dto.rule;

import lombok.Data;

/** 规则分页查询参数 */
@Data
public class RuleQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 规则编码（模糊） */
    private String ruleCode;
    /** 规则名称（模糊） */
    private String ruleName;
    /** 规则分类：1发票合规 2费用标准 3重复报销 4预算控制 5时限合规 6其他 */
    private Integer ruleCategory;
    /** 状态：0启用 1停用 */
    private Integer status;
}
