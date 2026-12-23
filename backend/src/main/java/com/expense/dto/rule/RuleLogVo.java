package com.expense.dto.rule;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 规则执行日志列表行（关联报销单号） */
@Data
public class RuleLogVo {
    private Integer id;
    private String batchNo;
    private Integer claimId;
    private String claimNo;
    private Integer ruleId;
    private String ruleCode;
    private String ruleName;
    private Integer ruleVersion;
    private Integer hitFlag;
    private Integer action;
    private Integer riskScore;
    private Integer targetType;
    private Integer targetId;
    private String actualValue;
    private String expectValue;
    private String message;
    private Integer costMs;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime executeTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
