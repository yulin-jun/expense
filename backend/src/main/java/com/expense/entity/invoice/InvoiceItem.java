package com.expense.entity.invoice;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * 发票明细行表 invoice_item
 * <p>增值税发票货物/服务清单，OCR 明细区识别结果。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class InvoiceItem extends BaseEntity {

    /** 所属发票ID */
    private Integer invoiceId;

    /** 行号 */
    private Integer itemNo;

    /** 货物或应税劳务名称 */
    private String goodsName;

    /** 规格型号 */
    private String spec;

    /** 单位 */
    private String unit;

    /** 数量 */
    private BigDecimal quantity;

    /** 单价 */
    private BigDecimal unitPrice;

    /** 金额（不含税） */
    private BigDecimal amount;

    /** 税率(%) */
    private BigDecimal taxRate;

    /** 税额 */
    private BigDecimal taxAmount;
}
