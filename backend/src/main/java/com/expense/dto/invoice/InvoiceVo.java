package com.expense.dto.invoice;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.expense.entity.invoice.InvoiceItem;

/** 发票列表 / 详情展示对象 */
@Data
public class InvoiceVo {
    private Integer id;
    private String invoiceNo;
    private String invoiceCode;
    private Integer invoiceType;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate invoiceDate;
    private String buyerName;
    private String buyerTaxNo;
    private String sellerName;
    private String sellerTaxNo;
    private BigDecimal totalAmount;
    private BigDecimal taxAmount;
    private BigDecimal withoutTaxAmount;
    private String checkCode;
    private String machineNo;
    private String filePath;
    private Integer fileType;
    private String fileMd5;
    private Integer ocrStatus;
    private BigDecimal ocrConfidence;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ocrTime;
    private Integer verifyStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;
    private String verifyRemark;
    private Integer claimId;
    private String claimNo;
    private Integer uploaderId;
    private Integer useFlag;
    private Integer duplicateFlag;
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    /** OCR 识别记录 ID（上传结果 / 识别结果查询时返回） */
    private Integer ocrId;
    /** 列表不返回明细，详情返回 */
    private List<InvoiceItem> items;
}
