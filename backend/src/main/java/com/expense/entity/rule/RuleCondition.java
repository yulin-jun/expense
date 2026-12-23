package com.expense.entity.rule;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 规则条件明细表 rule_condition
 * <p>一条规则可含多个条件，同 groupNo 为同组（组内按 logicType 组合），组按 sortNo 顺序求值。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class RuleCondition extends BaseEntity {

    /** 所属规则ID */
    private Integer ruleId;

    /** 条件组序号 */
    private Integer groupNo;

    /** 字段名，如 claim.totalAmount / invoice.invoiceDate / invoice.ocrConfidence */
    private String fieldName;

    /** 字段中文名，仅用于展示 */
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
