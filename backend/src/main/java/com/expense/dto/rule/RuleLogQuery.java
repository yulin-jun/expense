package com.expense.dto.rule;

import lombok.Data;

/** 规则执行日志分页查询参数 */
@Data
public class RuleLogQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 规则编码 / 规则名称 / 报销单号 / 批次号（模糊） */
    private String keyword;
    /** 是否命中：0未命中 1命中 */
    private Integer hitFlag;
    /** 命中动作：1通过 2警告 3拦截 */
    private Integer action;
}
