package com.expense.dto.rule;

import lombok.Data;

/** 费用标准分页查询参数 */
@Data
public class StandardQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 标准编码 / 标准名称（模糊） */
    private String keyword;
    private Integer claimType;
    private Integer expenseType;
    private Integer cityLevel;
    /** 状态：0启用 1停用 */
    private Integer status;
}
