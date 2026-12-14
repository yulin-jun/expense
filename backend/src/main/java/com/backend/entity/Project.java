package com.backend.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目表 project
 * <p>报销单按项目归集成本，used_amount 由审批通过/支付的报销单累加，供规则 R006 预算校验读取。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Project extends BaseEntity {

    /** 项目编号 */
    private String projectCode;

    /** 项目名称 */
    private String projectName;

    /** 归属部门ID */
    private Integer deptId;

    /** 项目负责人用户ID */
    private Integer managerId;

    /** 预算总额 */
    private BigDecimal budgetAmount;

    /** 已使用金额（累计报销额） */
    private BigDecimal usedAmount;

    /** 项目开始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    /** 项目结束日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;

    /** 状态：0进行中 1已结项 2已暂停 */
    private Integer status;

    /** 备注 */
    private String remark;
}
