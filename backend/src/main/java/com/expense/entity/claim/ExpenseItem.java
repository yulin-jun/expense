package com.expense.entity.claim;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 报销明细表 expense_item
 * <p>一行 = 一笔费用 + 一张发票（或无票费用）。invoice* 系列字段是对 invoice 表识别结果的
 * "时点快照"：发票被重新识别、被其他单据引用或发票池数据被修正时，历史报销记录仍保持提交时
 * 原貌，属有意反范式；invoiceId 保留指向发票池，用于重复报销校验与溯源。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ExpenseItem extends BaseEntity {

    /** 所属报销单ID */
    private Integer claimId;

    /** 单据内行号 */
    private Integer itemNo;

    /** 费用类型：1住宿 2城市间交通 3市内交通 4餐饮 5办公用品 6业务招待 7通讯 8其他 */
    private Integer expenseType;

    /** 费用发生日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate occurDate;

    /** 本行报销金额 */
    private BigDecimal amount;

    /** 本行税额 */
    private BigDecimal taxAmount;

    /** 费用说明 */
    private String description;

    /** 发生城市（差旅场景用于匹配城市级别标准） */
    private String city;

    /** 关联发票池ID，0表示无票费用 */
    private Integer invoiceId;

    // ==================== 以下为发票识别结果快照 ====================

    /** 【快照】发票号码 */
    private String invoiceNo;

    /** 【快照】发票代码 */
    private String invoiceCode;

    /** 【快照】发票类型：1增值税专票 2增值税普票 3电子发票 4火车票 5出租车票 6航空行程单 7其他 */
    private Integer invoiceType;

    /** 【快照】开票日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;

    /** 【快照】销售方名称 */
    private String sellerName;

    /** 【快照】销售方纳税人识别号 */
    private String sellerTaxNo;

    /** 【快照】购买方名称 */
    private String buyerName;

    /** 【快照】发票价税合计 */
    private BigDecimal invoiceAmount;

    /** 【快照】发票税额 */
    private BigDecimal invoiceTaxAmount;

    /** 【快照】校验码 */
    private String checkCode;

    /** 【快照】识别状态：0未识别 1识别中 2识别成功 3识别失败 */
    private Integer ocrStatus;

    /** 【快照】识别置信度 0-100 */
    private BigDecimal ocrConfidence;

    /** 【快照】核验状态：0未核验 1核验通过 2核验失败（识别成功即视为核验通过） */
    private Integer verifyStatus;
}
