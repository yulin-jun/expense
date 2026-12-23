package com.expense.dto.rule;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 新建 / 修改费用标准请求 */
@Data
public class StandardSaveRequest {
    private String standardCode;
    private String standardName;
    private Integer claimType;
    private Integer expenseType;
    private String jobLevel;
    private Integer cityLevel;
    private BigDecimal limitAmount;
    private Integer limitUnit;
    private BigDecimal exceedRatio;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expireDate;
    private Integer status;
    private String remark;
}
