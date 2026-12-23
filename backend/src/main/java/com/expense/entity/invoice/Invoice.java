package com.expense.entity.invoice;

import com.expense.entity.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发票表 invoice
 * <p>发票随报销单在保存/提交时上传，仅识别发票号码、类型、开票日期；一张报销单可关联多张发票。</p>
 * <p>核验口径：系统不具备税局验真接口，业务上以"OCR 识别成功"作为"发票核验通过"，
 * 故识别成功时由后台线程回写 verifyStatus=1、verifyRemark=识别信息；提交审批时按此字段校验。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Invoice extends BaseEntity {

    /** 发票号码（用于重复报销校验；未识别成功时为null） */
    private String invoiceNo;

    /** 发票代码 */
    private String invoiceCode;

    /** 发票类型：1增值税专票 2增值税普票 3电子发票 4火车票 5出租车票 6航空行程单 7其他 */
    private Integer invoiceType;

    /** 开票日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;

    /** 购买方名称 */
    private String buyerName;

    /** 购买方纳税人识别号 */
    private String buyerTaxNo;

    /** 销售方名称 */
    private String sellerName;

    /** 销售方纳税人识别号 */
    private String sellerTaxNo;

    /** 价税合计金额 */
    private BigDecimal totalAmount;

    /** 税额合计 */
    private BigDecimal taxAmount;

    /** 不含税金额 */
    private BigDecimal withoutTaxAmount;

    /** 校验码 */
    private String checkCode;

    /** 开票机号/机器编号 */
    private String machineNo;

    /** 原件存储路径（图片/PDF/OFD） */
    private String filePath;

    /** 文件类型：1图片 2PDF 3OFD */
    private Integer fileType;

    /** 文件MD5，用于同一张发票重复上传拦截 */
    private String fileMd5;

    /** 识别状态：0待识别 1识别中 2识别成功 3识别失败 */
    private Integer ocrStatus;

    /** 整体识别置信度 0-100 */
    private BigDecimal ocrConfidence;

    /** 识别完成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ocrTime;

    /** 核验状态（发票识别结果）：0未核验（识别中/识别失败） 1核验通过（识别成功） */
    private Integer verifyStatus;

    /** 核验时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;

    /** 发票识别信息：发票号码、类型、开票日期；识别失败时为失败原因 */
    private String verifyRemark;

    /** 当前关联报销单ID，0表示未报销 */
    private Integer claimId;

    /** 上传人用户ID */
    private Integer uploaderId;

    /** 使用状态：0未使用 1已使用 2已作废 */
    private Integer useFlag;

    /** 疑似重复标记：0正常 1疑似重复 */
    private Integer duplicateFlag;

    /** 备注 */
    private String remark;
}
