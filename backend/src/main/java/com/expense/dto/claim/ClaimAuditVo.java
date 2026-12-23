package com.expense.dto.claim;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 机审结论与命中明细 */
@Data
public class ClaimAuditVo {
    private Integer claimId;
    private Integer auditResult;
    private Integer riskLevel;
    private Integer riskScore;
    private Integer hitRuleCount;
    private String auditSummary;
    private List<Hit> hits;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Hit {
        private Integer id;
        private Integer ruleId;
        private String ruleCode;
        private String ruleName;
        private Integer action;
        private Integer score;
        private Integer targetType;
        private Integer targetId;
        private Integer targetNo;
        private String actualValue;
        private String expectValue;
        private String message;
    }
}
