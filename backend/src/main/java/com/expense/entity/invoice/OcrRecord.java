package com.expense.entity.invoice;

import com.expense.entity.common.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * OCR识别记录表 ocr_record
 * <p>每次识别请求写一条，保留引擎原始报文，便于复现与算法调优；
 * 结构化结果落在 invoice / invoice_item。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcrRecord extends BaseEntity {

    /** 关联发票ID */
    private Integer invoiceId;

    /** 识别请求流水号（第三方返回） */
    private String requestId;

    /** 识别引擎：BAIDU/TENCENT/ALIYUN/LOCAL 等 */
    private String engine;

    /** 识别方式：1图片识别 2PDF识别 3OFD识别 */
    private Integer ocrType;

    /** 本次识别的文件路径 */
    private String filePath;

    /** 结构化识别字段JSON（号码/金额/日期/购销方等） */
    private String fieldJson;

    /** 引擎原始返回报文 */
    private String rawResult;

    /** 整体置信度 */
    private BigDecimal confidence;

    /** 识别耗时(毫秒) */
    private Integer costMs;

    /** 状态：0待识别 1识别中 2识别成功 3识别失败（同 InvoiceDict.OcrStatus） */
    private Integer status;

    /** 失败原因 */
    private String errorMsg;
}
