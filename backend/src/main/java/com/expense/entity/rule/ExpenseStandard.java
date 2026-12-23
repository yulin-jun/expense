package com.expense.entity.rule;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 费用标准表 expense_standard
 * <p>规则 R005 按 (报销类型, 费用类型, 职级, 城市级别) 四元组命中唯一标准，超标即触发拦截。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ExpenseStandard extends BaseEntity {

    /** 标准编码 */
    private String standardCode;

    /** 标准名称 */
    private String standardName;

    /** 适用报销类型：0全部，其余同 ExpenseClaim.claimType */
    private Integer claimType;

    /** 适用费用类型：0全部，其余同 ExpenseItem.expenseType */
    private Integer expenseType;

    /** 适用职级，0表示不限 */
    private String jobLevel;

    /** 城市级别：0不限 1一线 2二线 3其他 */
    private Integer cityLevel;

    /** 限额值 */
    private BigDecimal limitAmount;

    /** 限额单位：1元/天 2元/次 3元/人/天 4按实报销(不限额) */
    private Integer limitUnit;

    /** 允许上浮比例(%)，10表示可超标准10% */
    private BigDecimal exceedRatio;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 失效日期，null表示长期有效 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expireDate;

    /** 状态：0启用 1停用 */
    private Integer status;

    /** 备注 */
    private String remark;
}
