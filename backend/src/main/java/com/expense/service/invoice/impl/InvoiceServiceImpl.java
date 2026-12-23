package com.expense.service.invoice.impl;

import com.expense.dict.common.DictUtils;
import com.expense.dict.invoice.InvoiceDict;
import com.expense.dto.invoice.InvoiceOcrVo;
import com.expense.dto.invoice.OcrEngineResult;
import com.expense.entity.invoice.Invoice;
import com.expense.entity.invoice.OcrRecord;
import com.expense.mapper.invoice.InvoiceMapper;
import com.expense.mapper.invoice.OcrRecordMapper;
import com.expense.service.invoice.InvoiceService;
import com.expense.service.invoice.OcrClient;
import com.expense.utils.ThreadLocalUtil;
import com.expense.utils.invoice.InvoiceTextParser;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 发票上传与异步识别：上传时只保存文件并落库（ocrStatus=待识别），
 * 报销单保存成功后由线程池识别关联发票，完成后回写发票号码/类型/日期及核验状态。
 */
@Service
public class InvoiceServiceImpl implements InvoiceService {

    private static final Log log = LogFactory.getLog(InvoiceServiceImpl.class);
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "bmp", "webp", "tif", "tiff", "pdf", "ofd");
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    @Value("${expense.upload-dir:./uploads/invoices}")
    private String uploadDir;

    @Autowired
    private InvoiceMapper invoiceMapper;
    @Autowired
    private OcrRecordMapper ocrRecordMapper;
    @Autowired
    private OcrClient ocrClient;
    @Autowired
    @Qualifier("invoiceOcrExecutor")
    private ThreadPoolTaskExecutor invoiceOcrExecutor;

    @Override
    public InvoiceOcrVo upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的发票文件");
        }
        String originalName = file.getOriginalFilename() == null ? "invoice" : file.getOriginalFilename().trim();
        String ext = extensionOf(originalName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new IllegalArgumentException("仅支持图片、PDF 或 OFD 格式的发票文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("发票文件不能超过 10MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("读取上传文件失败");
        }
        String md5 = DigestUtils.md5DigestAsHex(bytes);
        // 同一文件此前上传但未关联报销单（如从草稿移除）时清理旧记录后重新识别
        Invoice sameFile = invoiceMapper.findByFileMd5(md5);
        if (sameFile != null
                && (sameFile.getClaimId() == null || sameFile.getClaimId() == 0)
                && (sameFile.getUseFlag() == null || sameFile.getUseFlag() == 0)) {
            invoiceMapper.logicalDelete(sameFile.getId());
            deleteFileQuietly(sameFile.getFilePath());
        }

        String savedPath = storeFile(bytes, ext);
        Integer fileType = fileTypeOf(ext);
        Integer uploaderId = ThreadLocalUtil.getCurrentUserId();

        Invoice invoice = new Invoice();
        invoice.setInvoiceNo(null);
        invoice.setInvoiceCode("");
        invoice.setInvoiceType(InvoiceDict.InvoiceType.OTHER.getCode());
        invoice.setInvoiceDate(null);
        invoice.setBuyerName("");
        invoice.setBuyerTaxNo("");
        invoice.setSellerName("");
        invoice.setSellerTaxNo("");
        invoice.setTotalAmount(BigDecimal.ZERO);
        invoice.setTaxAmount(BigDecimal.ZERO);
        invoice.setWithoutTaxAmount(BigDecimal.ZERO);
        invoice.setCheckCode("");
        invoice.setMachineNo("");
        invoice.setFilePath(savedPath);
        invoice.setFileType(fileType);
        invoice.setFileMd5(md5);
        invoice.setOcrStatus(InvoiceDict.OcrStatus.WAITING.getCode());
        invoice.setOcrConfidence(BigDecimal.ZERO);
        invoice.setOcrTime(null);
        invoice.setVerifyStatus(InvoiceDict.VerifyStatus.NONE.getCode());
        invoice.setVerifyTime(null);
        invoice.setVerifyRemark("");
        invoice.setClaimId(0);
        invoice.setUploaderId(uploaderId == null ? 0 : uploaderId);
        invoice.setUseFlag(InvoiceDict.UseFlag.UNUSED.getCode());
        invoice.setDuplicateFlag(InvoiceDict.DuplicateFlag.NORMAL.getCode());
        invoice.setRemark("");
        invoiceMapper.insert(invoice);

        InvoiceOcrVo vo = new InvoiceOcrVo();
        vo.setInvoiceId(invoice.getId());
        vo.setStatus(invoice.getOcrStatus());
        vo.setMessage("上传成功，保存报销单后自动识别");
        vo.setInvoiceType(invoice.getInvoiceType());
        vo.setOcrConfidence(BigDecimal.ZERO);
        vo.setVerifyStatus(invoice.getVerifyStatus());
        vo.setVerifyRemark("");
        log.info("发票上传：invoiceId=" + invoice.getId() + "，文件=" + originalName + "，操作人=" + uploaderId);
        return vo;
    }

    @Override
    public void triggerRecognize(Integer claimId, List<Integer> invoiceIds) {
        if (claimId == null || invoiceIds == null || invoiceIds.isEmpty()) {
            return;
        }
        for (Integer invoiceId : new LinkedHashSet<>(invoiceIds)) {
            if (invoiceId == null || invoiceId <= 0) {
                continue;
            }
            try {
                invoiceOcrExecutor.execute(() -> recognizeOne(claimId, invoiceId));
            } catch (Exception e) {
                log.error("提交发票识别任务失败：invoiceId=" + invoiceId + "，claimId=" + claimId, e);
                markFailedQuietly(invoiceId, "提交识别任务失败：" + rootMessage(e));
            }
        }
    }

    /** 认领并发起单张发票识别，已被认领或非待识别的直接跳过 */
    private void recognizeOne(Integer claimId, Integer invoiceId) {
        try {
            if (invoiceMapper.claimForRecognize(invoiceId, claimId) != 1) {
                return;
            }
            Invoice invoice = invoiceMapper.findById(invoiceId);
            if (invoice == null) {
                return;
            }
            recognizeAsync(invoice);
        } catch (Exception e) {
            log.error("发票识别任务异常：invoiceId=" + invoiceId, e);
            markFailedQuietly(invoiceId, "识别异常：" + rootMessage(e));
        }
    }

    /** 后台线程识别并回写发票 */
    private void recognizeAsync(Invoice invoice) {
        Integer invoiceId = invoice.getId();
        String savedPath = invoice.getFilePath();
        Integer fileType = invoice.getFileType();
        Integer uploaderId = invoice.getUploaderId();
        String originalName = savedPath == null || savedPath.isBlank()
                ? "invoice-" + invoiceId : Path.of(savedPath).getFileName().toString();
        long start = System.currentTimeMillis();
        OcrEngineResult engineResult = null;
        String ocrError = null;
        try {
            byte[] bytes = Files.readAllBytes(Path.of(savedPath));
            engineResult = ocrClient.recognize(bytes, originalName);
        } catch (Exception e) {
            ocrError = "OCR 服务调用失败：" + rootMessage(e);
            log.warn("发票异步识别失败：invoiceId=" + invoiceId + "，" + ocrError);
        }
        int costMs = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - start);

        try {
            InvoiceTextParser.ParsedInvoice parsed = engineResult == null ? null : InvoiceTextParser.parse(engineResult);
            boolean success = parsed != null && parsed.invoiceNo != null && !parsed.invoiceNo.isBlank();
            String errorMsg;
            if (success) {
                errorMsg = "";
            } else if (ocrError != null) {
                errorMsg = ocrError;
            } else if (parsed == null) {
                errorMsg = "未识别到有效票面信息";
            } else {
                errorMsg = "未识别到发票号码";
            }
            errorMsg = truncate(errorMsg, 255);

            LocalDateTime now = LocalDateTime.now();
            Invoice updated = new Invoice();
            updated.setId(invoiceId);
            updated.setInvoiceNo(success ? parsed.invoiceNo : null);
            updated.setInvoiceType(success && parsed.invoiceType != null
                    ? parsed.invoiceType : InvoiceDict.InvoiceType.OTHER.getCode());
            updated.setInvoiceDate(success ? parsed.invoiceDate : null);
            updated.setOcrStatus(success ? InvoiceDict.OcrStatus.SUCCESS.getCode() : InvoiceDict.OcrStatus.FAILED.getCode());
            updated.setOcrConfidence(success && parsed.confidence != null ? parsed.confidence : BigDecimal.ZERO);
            updated.setOcrTime(now);
            updated.setVerifyStatus(success ? InvoiceDict.VerifyStatus.PASS.getCode() : InvoiceDict.VerifyStatus.NONE.getCode());
            updated.setVerifyTime(success ? now : null);
            updated.setVerifyRemark(success ? buildVerifyRemark(parsed) : errorMsg);
            updated.setDuplicateFlag(success
                    && invoiceMapper.countOtherActiveUsage(parsed.invoiceNo, null) > 0
                    ? InvoiceDict.DuplicateFlag.SUSPECTED.getCode() : InvoiceDict.DuplicateFlag.NORMAL.getCode());
            updated.setRemark(errorMsg);
            if (invoiceMapper.updateOcrResult(updated) == 0) {
                log.info("发票已被清理，跳过识别结果回写：invoiceId=" + invoiceId);
                return;
            }

            OcrRecord record = new OcrRecord();
            record.setInvoiceId(invoiceId);
            record.setRequestId(UUID.randomUUID().toString());
            record.setEngine("LOCAL");
            record.setOcrType(fileType);
            record.setFilePath(savedPath);
            record.setFieldJson(null);
            record.setRawResult(truncate(engineResult != null && engineResult.getText() != null
                    ? engineResult.getText() : errorMsg, 60000));
            record.setConfidence(updated.getOcrConfidence());
            record.setCostMs(costMs);
            record.setStatus(updated.getOcrStatus());
            record.setErrorMsg(errorMsg);
            ocrRecordMapper.insert(record);

            log.info("发票异步识别完成：invoiceId=" + invoiceId + "，ocrId=" + record.getId()
                    + "，号码=" + updated.getInvoiceNo() + "，类型=" + updated.getInvoiceType()
                    + "，开票日期=" + updated.getInvoiceDate() + "，核验状态=" + updated.getVerifyStatus()
                    + "，耗时=" + costMs + "ms，操作人=" + uploaderId);
        } catch (Exception e) {
            log.error("发票异步识别异常：invoiceId=" + invoiceId, e);
            markFailedQuietly(invoiceId, "识别异常：" + rootMessage(e));
        }
    }

    /** 核验说明即发票识别信息：号码、类型、开票日期 */
    private static String buildVerifyRemark(InvoiceTextParser.ParsedInvoice parsed) {
        String typeLabel = DictUtils.label(InvoiceDict.InvoiceType.class, parsed.invoiceType);
        return truncate("发票号码：" + (parsed.invoiceNo == null ? "" : parsed.invoiceNo)
                + "；发票类型：" + (typeLabel.isEmpty() ? "其他" : typeLabel)
                + "；开票日期：" + (parsed.invoiceDate == null ? "" : parsed.invoiceDate), 255);
    }

    /** 线程异常兜底：把发票置为识别失败，避免一直停留在识别中 */
    private void markFailedQuietly(Integer invoiceId, String message) {
        try {
            String msg = truncate(message, 255);
            Invoice invoice = new Invoice();
            invoice.setId(invoiceId);
            invoice.setInvoiceNo(null);
            invoice.setInvoiceType(InvoiceDict.InvoiceType.OTHER.getCode());
            invoice.setInvoiceDate(null);
            invoice.setOcrStatus(InvoiceDict.OcrStatus.FAILED.getCode());
            invoice.setOcrConfidence(BigDecimal.ZERO);
            invoice.setOcrTime(LocalDateTime.now());
            invoice.setVerifyStatus(InvoiceDict.VerifyStatus.NONE.getCode());
            invoice.setVerifyTime(null);
            invoice.setVerifyRemark(msg);
            invoice.setDuplicateFlag(InvoiceDict.DuplicateFlag.NORMAL.getCode());
            invoice.setRemark(msg);
            invoiceMapper.updateOcrResult(invoice);
        } catch (Exception e) {
            log.error("回写发票识别失败状态异常：invoiceId=" + invoiceId, e);
        }
    }

    private String storeFile(byte[] bytes, String ext) {
        try {
            Path dir = Path.of(uploadDir, LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")))
                    .toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path dest = dir.resolve(UUID.randomUUID().toString().replace("-", "") + "." + ext);
            Files.write(dest, bytes);
            return dest.toString();
        } catch (IOException e) {
            throw new IllegalArgumentException("保存发票文件失败：" + e.getMessage());
        }
    }

    private void deleteFileQuietly(String path) {
        try {
            if (path != null) {
                Files.deleteIfExists(Path.of(path));
            }
        } catch (Exception ignored) {
            // 清理失败不影响主流程
        }
    }

    private static String extensionOf(String name) {
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) {
            return "";
        }
        return name.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private static Integer fileTypeOf(String ext) {
        if ("pdf".equals(ext)) {
            return InvoiceDict.FileType.PDF.getCode();
        }
        if ("ofd".equals(ext)) {
            return InvoiceDict.FileType.OFD.getCode();
        }
        return InvoiceDict.FileType.IMAGE.getCode();
    }

    private static String rootMessage(Throwable e) {
        Throwable cur = e;
        while (cur != null) {
            String msg = cur.getMessage();
            if (msg != null && !msg.isBlank()) {
                return msg;
            }
            Throwable next = cur.getCause();
            cur = next == cur ? null : next;
        }
        cur = e;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur.getClass().getSimpleName();
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
