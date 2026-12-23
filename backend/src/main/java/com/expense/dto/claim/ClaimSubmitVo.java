package com.expense.dto.claim;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 提交审批结果 */
@Data
public class ClaimSubmitVo {
    private Integer status;
    /** 提交时的发票提示（识别失败 / 已被其他报销单使用），不拦截提交 */
    private List<String> invoiceWarnings = new ArrayList<>();
    /** 提交时的规则警告提示（命中警告规则，不拦截提交） */
    private List<String> ruleWarnings = new ArrayList<>();
}
