package com.expense.service.rule;

import com.expense.dto.common.PageResult;
import com.expense.dto.rule.StandardQuery;
import com.expense.dto.rule.StandardSaveRequest;
import com.expense.entity.rule.ExpenseStandard;

/** 费用标准维护与四元组匹配 */
public interface StandardService {

    PageResult<ExpenseStandard> page(StandardQuery query);

    ExpenseStandard detail(Integer id);

    ExpenseStandard create(StandardSaveRequest req);

    void update(Integer id, StandardSaveRequest req);

    void delete(Integer id);

    /** 按报销类型 + 费用类型 + 职级 + 城市级别匹配当前生效标准，无匹配返回 null */
    ExpenseStandard match(Integer claimType, Integer expenseType, String jobLevel, Integer cityLevel);

    /** 填单阶段标准提示：按城市文本推断城市级别后匹配当前生效标准，无匹配返回 null */
    ExpenseStandard hint(Integer claimType, Integer expenseType, String city, String jobLevel);
}
