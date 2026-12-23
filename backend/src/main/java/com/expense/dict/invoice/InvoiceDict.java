package com.expense.dict.invoice;

import com.expense.dict.common.CodeDict;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 发票与识别模块字典（对应 invoice / invoice_item / ocr_record 表）。
 * <p>ocr_record.ocr_type 与 {@link FileType} 取值同构，统一复用本字典，不再单独定义。</p>
 */
public final class InvoiceDict {

    private InvoiceDict() {
    }

    /** 发票类型：invoice.invoice_type */
    @Getter
    @AllArgsConstructor
    public enum InvoiceType implements CodeDict<Integer> {
        SPECIAL_VAT(1, "增值税专用发票"),
        NORMAL_VAT(2, "增值税普通发票"),
        ELECTRONIC(3, "电子发票"),
        TRAIN(4, "火车票"),
        TAXI(5, "出租车票"),
        AIR_TICKET(6, "航空运输电子客票行程单"),
        OTHER(7, "其他");

        private final Integer code;
        private final String label;

        /** 是否为增值税发票：仅此类发票有发票代码与明细货物清单 */
        public boolean isVatInvoice() {
            return this == SPECIAL_VAT || this == NORMAL_VAT || this == ELECTRONIC;
        }
    }

    /** 识别状态：invoice.ocr_status、expense_item.ocr_status、ocr_record.status */
    @Getter
    @AllArgsConstructor
    public enum OcrStatus implements CodeDict<Integer> {
        WAITING(0, "待识别"),
        PROCESSING(1, "识别中"),
        SUCCESS(2, "识别成功"),
        FAILED(3, "识别失败");

        private final Integer code;
        private final String label;

        /** 识别成功即为业务上的核验通过，见 {@link VerifyStatus} */
        public boolean isSuccess() {
            return this == SUCCESS;
        }
    }

    /**
     * 核验状态：invoice.verify_status、expense_item.verify_status。
     * <p>系统未接入税局验真接口，识别成功即置为核验通过；字段独立保留以便后续接入。</p>
     */
    @Getter
    @AllArgsConstructor
    public enum VerifyStatus implements CodeDict<Integer> {
        NONE(0, "未核验"),
        PASS(1, "核验通过"),
        FAIL(2, "核验失败");

        private final Integer code;
        private final String label;
    }

    /** 文件类型：invoice.file_type、ocr_record.ocr_type */
    @Getter
    @AllArgsConstructor
    public enum FileType implements CodeDict<Integer> {
        IMAGE(1, "图片"),
        PDF(2, "PDF"),
        OFD(3, "OFD");

        private final Integer code;
        private final String label;
    }

    /** 发票使用状态：invoice.use_flag */
    @Getter
    @AllArgsConstructor
    public enum UseFlag implements CodeDict<Integer> {
        UNUSED(0, "未使用"),
        USED(1, "已使用"),
        VOIDED(2, "已作废");

        private final Integer code;
        private final String label;

        /** 是否可被报销单引用：仅未使用的发票可关联 */
        public boolean usable() {
            return this == UNUSED;
        }
    }

    /** 疑似重复标记：invoice.duplicate_flag */
    @Getter
    @AllArgsConstructor
    public enum DuplicateFlag implements CodeDict<Integer> {
        NORMAL(0, "正常"),
        SUSPECTED(1, "疑似重复");

        private final Integer code;
        private final String label;

        public boolean isSuspected() {
            return this == SUSPECTED;
        }
    }
}
