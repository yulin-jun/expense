package com.expense.controller.invoice;

import com.expense.dict.invoice.InvoiceDict;
import com.expense.dto.invoice.InvoiceOcrVo;
import com.expense.entity.common.Result;
import com.expense.security.PermissionChecker;
import com.expense.service.invoice.InvoiceService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 发票上传识别：仅保留上传识别接口，发票随报销单在保存/提交时上传。
 */
@RestController
@RequestMapping("/api/invoice")
public class InvoiceController {

    private static final Log log = LogFactory.getLog(InvoiceController.class);

    @Autowired
    private InvoiceService invoiceService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 上传发票文件并触发 OCR 识别（仅识别号码、类型、开票日期） */
    @PostMapping("/ocr")
    public Result<InvoiceOcrVo> upload(@RequestParam("file") MultipartFile file) {
        permissionChecker.require("invoice:upload");
        InvoiceOcrVo vo = invoiceService.upload(file);
        String desc = "上传发票并识别：文件名=" + file.getOriginalFilename() + "，invoiceId=" + vo.getInvoiceId()
                + "，类型=" + vo.getInvoiceType() + "，发票号码=" + vo.getInvoiceNo()
                + "，开票日期=" + vo.getInvoiceDate() + "，识别状态=" + vo.getStatus();
        if (InvoiceDict.OcrStatus.FAILED.getCode().equals(vo.getStatus())) {
            log.warn(desc + "，说明：" + vo.getMessage());
        } else {
            log.info(desc);
        }
        return Result.success(vo);
    }
}
