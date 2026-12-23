package com.expense.dto.rule;

import com.expense.entity.rule.Rule;
import com.expense.entity.rule.RuleCondition;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/** 规则详情（含可视化条件） */
@Data
@EqualsAndHashCode(callSuper = true)
public class RuleVo extends Rule {
    private List<RuleCondition> conditions = new ArrayList<>();
}
