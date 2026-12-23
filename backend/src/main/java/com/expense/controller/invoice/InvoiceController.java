package com.expense.controller.invoice;

import com.expense.dict.invoice.InvoiceDict;
import com.expense.dto.invoice.DuplicateCheckVo;
import com.expense.dto.invoice.InvoiceOcrVo;
import com.expense.dto.invoice.InvoiceQuery;
import com.expense.dto.invoice.InvoiceUpdateRequest;
import com.expense.dto.invoice.InvoiceVerifyRequest;
import com.expense.dto.invoice.InvoiceVo;
import com.expense.dto.common.PageResult;
import com.expense.entity.common.Result;
import com.expense.security.PermissionChecker;
import com.expense.service.invoice.InvoiceService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 发票池：上传 OCR 识别、票面校对、人工核验与重复报销校验。
 * 查询需要 invoice:view，上传/删除需要 invoice:upload；校对与核验额外允许财务机审复核人员（claim:audit）。
 */
@RestController
@RequestMapping("/api/invoice")
public class InvoiceController {

    private static final Log log = LogFactory.getLog(InvoiceController.class);

    @Autowired
    private InvoiceService invoiceService;
    @Autowired
    private PermissionChecker permissionChecker;

    /** 发票池分页 */
    @GetMapping("/page")
    public Result<PageResult<InvoiceVo>> page(InvoiceQuery query) {
        permissionChecker.require("invoice:view");
        PageResult<InvoiceVo> page = invoiceService.page(query);
        log.info("查询发票池分页：pageNum=" + query.getPageNum() + "，pageSize=" + query.getPageSize()
                + "，invoiceNo=" + query.getInvoiceNo() + "，invoiceType=" + query.getInvoiceType()
                + "，useFlag=" + query.getUseFlag() + "，ocrStatus=" + query.getOcrStatus()
                + "，verifyStatus=" + query.getVerifyStatus()
                + "，返回 total=" + page.getTotal() + "，本页 " + recordsSize(page.getRecords()) + " 条");
        return Result.success(page);
    }

    /** 发票详情（含识别明细行） */
    @GetMapping("/{id}")
    public Result<InvoiceVo> detail(@PathVariable Integer id) {
        permissionChecker.require("invoice:view");
        InvoiceVo vo = invoiceService.detail(id);
        log.info("查询发票详情：id=" + id + "，invoiceNo=" + vo.getInvoiceNo()
                + "，ocrStatus=" + vo.getOcrStatus() + "，verifyStatus=" + vo.getVerifyStatus()
                + "，useFlag=" + vo.getUseFlag() + "，识别明细 " + recordsSize(vo.getItems()) + " 条");
        return Result.success(vo);
    }

    /** 上传发票文件并触发 OCR 识别 */
    @PostMapping("/ocr")
    public Result<InvoiceOcrVo> upload(@RequestParam("file") MultipartFile file) {
        permissionChecker.require("invoice:upload");
        InvoiceOcrVo vo = invoiceService.upload(file);
        String desc = "上传发票并识别：文件名=" + file.getOriginalFilename() + "，大小=" + file.getSize()
                + "字节，invoiceId=" + vo.getInvoiceId() + "，识别状态=" + vo.getStatus()
                + "，invoiceNo=" + vo.getInvoiceNo() + "，价税合计=" + vo.getTotalAmount()
                + "，明细 " + recordsSize(vo.getItems()) + " 条";
        if (InvoiceDict.OcrStatus.FAILED.getCode().equals(vo.getStatus())) {
            log.warn(desc + "，说明：" + vo.getMessage());
        } else {
            log.info(desc);
        }
        return Result.success(vo);
    }

    /** 查询识别结果（按 OCR 记录 ID） */
    @GetMapping("/ocr/{ocrId}")
    public Result<InvoiceVo> ocrResult(@PathVariable Integer ocrId) {
        permissionChecker.require("invoice:view");
        InvoiceVo vo = invoiceService.ocrResult(ocrId);
        log.info("查询发票识别结果：ocrId=" + ocrId + "，invoiceNo=" + vo.getInvoiceNo()
                + "，ocrStatus=" + vo.getOcrStatus() + "，明细 " + recordsSize(vo.getItems()) + " 条");
        return Result.success(vo);
    }

    /** 人工校对 / 补录票面信息（仅未使用发票可改） */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id, @RequestBody InvoiceUpdateRequest req) {
        permissionChecker.requireAny("invoice:upload", "claim:audit");
        invoiceService.update(id, req);
        log.info("校对发票票面：id=" + id + "，invoiceNo=" + req.getInvoiceNo()
                + "，价税合计=" + req.getTotalAmount() + "，税额=" + req.getTaxAmount());
        return Result.success();
    }

    /** 人工核验通过 / 不通过（仅未使用发票可改） */
    @PutMapping("/{id}/verify")
    public Result<Void> verify(@PathVariable Integer id, @RequestBody InvoiceVerifyRequest req) {
        permissionChecker.requireAny("claim:audit", "invoice:upload");
        invoiceService.verify(id, req);
        String desc = "人工核验发票：id=" + id + "，verifyStatus=" + req.getVerifyStatus()
                + "，备注=" + (req.getRemark() == null || req.getRemark().isBlank() ? "无" : req.getRemark());
        if (InvoiceDict.VerifyStatus.FAIL.getCode().equals(req.getVerifyStatus())) {
            log.warn(desc);
        } else {
            log.info(desc);
        }
        return Result.success();
    }

    /** 删除未使用发票（逻辑删除） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        permissionChecker.require("invoice:upload");
        invoiceService.delete(id);
        log.info("删除发票：id=" + id);
        return Result.success();
    }

    /** 重复报销校验：按发票号码查询是否已被其他报销单占用 */
    @GetMapping("/duplicate-check")
    public Result<DuplicateCheckVo> duplicateCheck(
            @RequestParam("invoiceNo") String invoiceNo,
            @RequestParam(value = "excludeClaimId", required = false) Integer excludeClaimId) {
        permissionChecker.require("invoice:view");
        DuplicateCheckVo vo = invoiceService.duplicateCheck(invoiceNo, excludeClaimId);
        String desc = "重复报销校验：invoiceNo=" + invoiceNo + "，duplicated=" + vo.isDuplicated()
                + "，关联报销单=" + (vo.getClaimNo() == null ? "无" : vo.getClaimNo())
                + "，说明：" + vo.getMessage();
        if (vo.isDuplicated()) {
            log.warn(desc);
        } else {
            log.info(desc);
        }
        return Result.success(vo);
    }

    private static int recordsSize(java.util.List<?> list) {
        return list == null ? 0 : list.size();
    }
}
