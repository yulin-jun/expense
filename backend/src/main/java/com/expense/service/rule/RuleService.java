package com.expense.service.rule;

import com.expense.dto.common.PageResult;
import com.expense.dto.rule.RuleLogQuery;
import com.expense.dto.rule.RuleLogVo;
import com.expense.dto.rule.RuleQuery;
import com.expense.dto.rule.RuleSaveRequest;
import com.expense.dto.rule.RuleVo;
import com.expense.entity.rule.Rule;

import java.util.List;

/** 规则引擎：审核规则维护与执行日志查询（求值引擎在提交审批时按可视化条件执行） */
public interface RuleService {

    PageResult<Rule> page(RuleQuery query);

    RuleVo detail(Integer id);

    Rule create(RuleSaveRequest req);

    void update(Integer id, RuleSaveRequest req);

    void updateStatus(Integer id, Integer status);

    PageResult<RuleLogVo> pageLogs(RuleLogQuery query);

    /** 按报销单查询规则执行日志（报销单详情页展示） */
    List<RuleLogVo> listLogsByClaim(Integer claimId);
}
