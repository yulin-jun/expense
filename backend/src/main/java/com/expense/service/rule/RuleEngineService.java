package com.expense.service.rule;

import com.expense.dto.rule.RuleExecuteResult;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.claim.ExpenseItem;
import com.expense.entity.invoice.Invoice;

import java.util.List;

/** 规则求值引擎：提交审批时按启用规则的可视化条件求值并写执行日志 */
public interface RuleEngineService {

    /**
     * 对报销单执行全部启用规则（仅按 rule_condition 可视化条件求值），
     * 写入 rule_execute_log（含未命中记录），返回拦截/警告提示。
     */
    RuleExecuteResult execute(ExpenseClaim claim, List<ExpenseItem> items, List<Invoice> invoices);
}
