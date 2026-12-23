package com.expense.dto.rule;

import lombok.Data;

/** 规则条件明细请求 */
@Data
public class RuleConditionRequest {
    /** 条件组序号，默认 1 */
    private Integer groupNo;
    /** 字段名，如 claim.total_amount */
    private String fieldName;
    /** 字段中文名 */
    private String fieldLabel;
    /** 运算符：eq ne gt ge lt le between in not_in contains not_null */
    private String operator;
    /** 比较值；between/in 用逗号分隔 */
    private String fieldValue;
    /** 值类型：1数字 2文本 3日期 4枚举 */
    private Integer valueType;
    /** 组内逻辑：1且 2或 */
    private Integer logicType;
    /** 组内排序 */
    private Integer sortNo;
}
