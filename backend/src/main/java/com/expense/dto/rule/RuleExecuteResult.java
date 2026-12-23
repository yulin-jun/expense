package com.expense.dto.rule;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 规则引擎执行结果（提交审批时返回） */
@Data
public class RuleExecuteResult {
    /** 本次执行批次号 */
    private String batchNo;
    /** 命中拦截规则的提示（阻断提交） */
    private List<String> blockedMessages = new ArrayList<>();
    /** 命中警告规则的提示（允许提交） */
    private List<String> warningMessages = new ArrayList<>();
}
