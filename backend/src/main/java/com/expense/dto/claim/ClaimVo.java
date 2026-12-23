package com.expense.dto.claim;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 报销单列表行 / 详情对象 */
@Data
public class ClaimVo {
    private Integer id;
    private String claimNo;
    private Integer applicantId;
    private String applicantName;
    private Integer deptId;
    private Integer companyId;
    private Integer claimType;
    private String title;
    private String reason;
    private BigDecimal totalAmount;
    private BigDecimal invoiceAmount;
    private Integer invoiceCount;
    private Integer status;
    private Integer auditResult;
    private Integer riskLevel;
    private Integer riskScore;
    private Integer hitRuleCount;
    private String auditSummary;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;
    private BigDecimal payAmount;
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    /** 详情返回，列表为 null */
    private List<ClaimItemVo> items;
}
