package com.expense.service.invoice.impl;

import com.expense.dict.common.DictUtils;
import com.expense.dict.invoice.InvoiceDict;
import com.expense.dto.claim.ClaimRef;
import com.expense.dto.invoice.DuplicateCheckVo;
import com.expense.dto.invoice.InvoiceOcrVo;
import com.expense.dto.invoice.InvoiceQuery;
import com.expense.dto.invoice.InvoiceUpdateRequest;
import com.expense.dto.invoice.InvoiceVerifyRequest;
import com.expense.dto.invoice.InvoiceVo;
import com.expense.dto.invoice.OcrEngineResult;
import com.expense.dto.common.PageResult;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.entity.invoice.Invoice;
import com.expense.entity.invoice.InvoiceItem;
import com.expense.entity.invoice.OcrRecord;
import com.expense.exception.ForbiddenException;
import com.expense.mapper.claim.ExpenseClaimMapper;
import com.expense.mapper.claim.ExpenseItemMapper;
import com.expense.mapper.invoice.InvoiceItemMapper;
import com.expense.mapper.invoice.InvoiceMapper;
import com.expense.mapper.invoice.OcrRecordMapper;
import com.expense.security.DataScopeFilter;
import com.expense.security.DataScopeService;
import com.expense.service.invoice.InvoiceService;
import com.expense.service.invoice.OcrClient;
import com.expense.utils.invoice.InvoiceTextParser;
import com.expense.utils.ThreadLocalUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class InvoiceServiceImpl implements InvoiceService {

    private static final Log log = LogFactory.getLog(InvoiceServiceImpl.class);
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "bmp", "webp", "tif", "tiff", "pdf", "ofd");
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final Pattern INVOICE_NO_PATTERN = Pattern.compile("^[A-Za-z0-9]{6,32}$");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final BigDecimal MIN_CONFIDENCE = new BigDecimal("80");

    @Value("${expense.upload-dir:./uploads/invoices}")
    private String uploadDir;

    @Autowired
    private InvoiceMapper invoiceMapper;
    @Autowired
    private InvoiceItemMapper invoiceItemMapper;
    @Autowired
    private OcrRecordMapper ocrRecordMapper;
    @Autowired
    private ExpenseClaimMapper expenseClaimMapper;
    @Autowired
    private ExpenseItemMapper expenseItemMapper;
    @Autowired
    private OcrClient ocrClient;
    @Autowired
    private DataScopeService dataScopeService;

    @Override
    public PageResult<InvoiceVo> page(InvoiceQuery query) {
        InvoiceQuery q = query == null ? new InvoiceQuery() : query;
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null ? 10 : Math.min(Math.max(q.getPageSize(), 1), 100);
        if (q.getInvoiceNo() != null) {
            String no = q.getInvoiceNo().trim();
            q.setInvoiceNo(no.isEmpty() ? null : no);
        }
        DataScopeFilter filter = dataScopeService.currentFilter();
        long total = invoiceMapper.count(q, filter);
        List<InvoiceVo> records = total == 0 ? new ArrayList<>()
                : invoiceMapper.page(q, filter, (pageNum - 1) * pageSize, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    public InvoiceVo detail(Integer id) {
        Invoice invoice = requireInvoice(id);
        checkAccess(invoice);
        InvoiceVo vo = invoiceMapper.findVoById(id);
        if (vo == null) {
            throw new IllegalArgumentException("发票不存在");
        }
        vo.setItems(invoiceItemMapper.selectByInvoiceId(id));
        return vo;
    }

    @Override
    @Transactional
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
        Invoice sameFile = invoiceMapper.findByFileMd5(md5);
        if (sameFile != null) {
            // 识别失败的占位记录（未识别票号、未关联报销单）不作为重复依据，清理后允许重新上传
            boolean staleFailed = sameFile.getOcrStatus() != null
                    && sameFile.getOcrStatus() == InvoiceDict.OcrStatus.FAILED.getCode()
                    && (sameFile.getInvoiceNo() == null || sameFile.getInvoiceNo().isBlank())
                    && (sameFile.getUseFlag() == null || sameFile.getUseFlag() == InvoiceDict.UseFlag.UNUSED.getCode())
                    && (sameFile.getClaimId() == null || sameFile.getClaimId() == 0);
            if (staleFailed) {
                invoiceMapper.logicalDelete(sameFile.getId());
                deleteFileQuietly(sameFile.getFilePath());
                log.info("清理识别失败的发票占位记录后重新上传：id=" + sameFile.getId());
            } else {
                throw new IllegalArgumentException("该发票文件已上传（发票号码："
                        + (sameFile.getInvoiceNo() == null || sameFile.getInvoiceNo().isBlank() ? "未识别" : sameFile.getInvoiceNo())
                        + "），请勿重复上传");
            }
        }

        String savedPath = storeFile(bytes, ext);
        Integer fileType = fileTypeOf(ext);
        Integer uploaderId = ThreadLocalUtil.getCurrentUserId();

        long start = System.currentTimeMillis();
        OcrEngineResult engineResult = null;
        String ocrError = null;
        try {
            engineResult = ocrClient.recognize(bytes, originalName);
        } catch (Exception e) {
            ocrError = "OCR 服务调用失败：" + rootMessage(e);
            log.warn("OCR 服务调用失败，发票先按识别失败入库：" + ocrError);
        }
        int costMs = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - start);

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
            errorMsg = "未识别到发票号码，请人工补录";
        }
        errorMsg = truncate(errorMsg, 255);

        if (success) {
            Invoice existingNo = invoiceMapper.findByInvoiceNo(parsed.invoiceNo);
            if (existingNo != null) {
                deleteFileQuietly(savedPath);
                throw new IllegalArgumentException(buildDuplicateMessage(existingNo, parsed.invoiceNo));
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Invoice invoice = new Invoice();
        invoice.setInvoiceNo(success ? parsed.invoiceNo : null);
        invoice.setInvoiceCode(success ? nvlStr(parsed.invoiceCode) : "");
        invoice.setInvoiceType(success && parsed.invoiceType != null ? parsed.invoiceType : 7);
        invoice.setInvoiceDate(success ? parsed.invoiceDate : null);
        invoice.setBuyerName(success ? nvlStr(parsed.buyerName) : "");
        invoice.setBuyerTaxNo(success ? nvlStr(parsed.buyerTaxNo) : "");
        invoice.setSellerName(success ? nvlStr(parsed.sellerName) : "");
        invoice.setSellerTaxNo(success ? nvlStr(parsed.sellerTaxNo) : "");
        invoice.setTotalAmount(success ? scaleMoney(parsed.totalAmount) : BigDecimal.ZERO);
        invoice.setTaxAmount(success ? scaleMoney(parsed.taxAmount) : BigDecimal.ZERO);
        invoice.setWithoutTaxAmount(success ? scaleMoney(parsed.withoutTaxAmount) : BigDecimal.ZERO);
        invoice.setCheckCode(success ? nvlStr(parsed.checkCode) : "");
        invoice.setMachineNo("");
        invoice.setFilePath(savedPath);
        invoice.setFileType(fileType);
        invoice.setFileMd5(md5);
        invoice.setOcrStatus(success ? InvoiceDict.OcrStatus.SUCCESS.getCode() : InvoiceDict.OcrStatus.FAILED.getCode());
        invoice.setOcrConfidence(success ? parsed.confidence : BigDecimal.ZERO);
        invoice.setOcrTime(engineResult == null ? null : now);
        invoice.setVerifyStatus(success ? InvoiceDict.VerifyStatus.PASS.getCode() : InvoiceDict.VerifyStatus.NONE.getCode());
        invoice.setVerifyTime(success ? now : null);
        invoice.setVerifyRemark(success ? "OCR识别成功，自动核验通过" : "");
        invoice.setClaimId(0);
        invoice.setUploaderId(uploaderId == null ? 0 : uploaderId);
        invoice.setUseFlag(InvoiceDict.UseFlag.UNUSED.getCode());
        invoice.setDuplicateFlag(InvoiceDict.DuplicateFlag.NORMAL.getCode());
        invoice.setRemark(errorMsg);
        invoiceMapper.insert(invoice);

        List<InvoiceItem> items = new ArrayList<>();
        if (success && parsed.items != null && !parsed.items.isEmpty()) {
            for (InvoiceItem item : parsed.items) {
                item.setInvoiceId(invoice.getId());
                if (item.getGoodsName() != null && item.getGoodsName().length() > 255) {
                    item.setGoodsName(item.getGoodsName().substring(0, 255));
                }
                items.add(item);
            }
            invoiceItemMapper.batchInsert(items);
        }

        OcrRecord record = new OcrRecord();
        record.setInvoiceId(invoice.getId());
        record.setRequestId(UUID.randomUUID().toString());
        record.setEngine("LOCAL");
        record.setOcrType(fileType);
        record.setFilePath(savedPath);
        record.setFieldJson(null);
        record.setRawResult(truncate(engineResult != null && engineResult.getText() != null
                ? engineResult.getText() : errorMsg, 60000));
        record.setConfidence(success ? parsed.confidence : BigDecimal.ZERO);
        record.setCostMs(costMs);
        record.setStatus(InvoiceDict.OcrStatus.SUCCESS.getCode().equals(invoice.getOcrStatus())
                ? InvoiceDict.OcrStatus.SUCCESS.getCode() : InvoiceDict.OcrStatus.FAILED.getCode());
        record.setErrorMsg(errorMsg);
        ocrRecordMapper.insert(record);

        log.info("发票上传识别：invoiceId=" + invoice.getId() + "，ocrId=" + record.getId()
                + "，号码=" + invoice.getInvoiceNo() + "，状态=" + invoice.getOcrStatus()
                + "，耗时=" + costMs + "ms，操作人=" + uploaderId);

        InvoiceOcrVo vo = new InvoiceOcrVo();
        vo.setOcrId(record.getId());
        vo.setInvoiceId(invoice.getId());
        vo.setStatus(invoice.getOcrStatus());
        vo.setMessage(success ? "识别成功" : errorMsg);
        vo.setInvoiceNo(invoice.getInvoiceNo());
        vo.setInvoiceDate(invoice.getInvoiceDate());
        vo.setBuyerName(invoice.getBuyerName());
        vo.setSellerName(invoice.getSellerName());
        vo.setTotalAmount(invoice.getTotalAmount());
        vo.setTaxAmount(invoice.getTaxAmount());
        vo.setOcrConfidence(invoice.getOcrConfidence());
        vo.setOcrTime(invoice.getOcrTime());
        vo.setItems(items);
        return vo;
    }

    @Override
    public InvoiceVo ocrResult(Integer ocrId) {
        OcrRecord record = ocrId == null ? null : ocrRecordMapper.findById(ocrId);
        if (record == null) {
            throw new IllegalArgumentException("识别记录不存在");
        }
        if (record.getInvoiceId() != null && record.getInvoiceId() > 0) {
            InvoiceVo vo = detail(record.getInvoiceId());
            vo.setOcrId(record.getId());
            return vo;
        }
        InvoiceVo vo = new InvoiceVo();
        vo.setOcrId(record.getId());
        vo.setOcrStatus(record.getStatus());
        vo.setOcrConfidence(record.getConfidence());
        vo.setOcrTime(record.getCreateTime());
        vo.setVerifyStatus(InvoiceDict.VerifyStatus.NONE.getCode());
        vo.setVerifyRemark(record.getErrorMsg());
        vo.setItems(new ArrayList<>());
        return vo;
    }

    @Override
    @Transactional
    public void update(Integer id, InvoiceUpdateRequest req) {
        Invoice existing = requireInvoice(id);
        checkAccess(existing);
        if (isUsed(existing)) {
            throw new IllegalArgumentException("发票已被报销单使用，不能修改票面信息");
        }
        if (req == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
        String invoiceNo = trim(req.getInvoiceNo());
        if (!INVOICE_NO_PATTERN.matcher(invoiceNo).matches()) {
            throw new IllegalArgumentException("发票号码需为 6 ~ 32 位字母或数字");
        }
        Invoice same = invoiceMapper.findByInvoiceNo(invoiceNo);
        if (same != null && !Objects.equals(same.getId(), id)) {
            throw new IllegalArgumentException("发票号码已存在，不能重复登记");
        }
        Integer invoiceType = req.getInvoiceType() == null ? existing.getInvoiceType() : req.getInvoiceType();
        if (!DictUtils.valid(InvoiceDict.InvoiceType.class, invoiceType)) {
            throw new IllegalArgumentException("发票类型无效");
        }
        BigDecimal total = req.getTotalAmount();
        if (total == null || total.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("价税合计金额必须大于等于 0");
        }
        total = scaleMoney(total);
        if (total.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("价税合计金额超出允许范围");
        }
        BigDecimal tax = req.getTaxAmount() == null ? BigDecimal.ZERO : req.getTaxAmount();
        if (tax.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("税额不能为负数");
        }
        tax = scaleMoney(tax);
        if (tax.compareTo(total) > 0) {
            throw new IllegalArgumentException("税额不能大于价税合计");
        }
        BigDecimal without = req.getWithoutTaxAmount();
        if (without == null) {
            without = total.subtract(tax);
        } else {
            if (without.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("不含税金额不能为负数");
            }
            if (without.compareTo(total) > 0) {
                throw new IllegalArgumentException("不含税金额不能大于价税合计");
            }
            without = scaleMoney(without);
        }

        existing.setInvoiceNo(invoiceNo);
        existing.setInvoiceCode(limit(trim(req.getInvoiceCode()), 32, "发票代码"));
        existing.setInvoiceType(invoiceType);
        existing.setInvoiceDate(req.getInvoiceDate());
        existing.setBuyerName(limit(trim(req.getBuyerName()), 128, "购买方名称"));
        existing.setBuyerTaxNo(limit(trim(req.getBuyerTaxNo()), 32, "购买方纳税人识别号"));
        existing.setSellerName(limit(trim(req.getSellerName()), 128, "销售方名称"));
        existing.setSellerTaxNo(limit(trim(req.getSellerTaxNo()), 32, "销售方纳税人识别号"));
        existing.setTotalAmount(total);
        existing.setTaxAmount(tax);
        existing.setWithoutTaxAmount(without);
        existing.setCheckCode(limit(trim(req.getCheckCode()), 32, "校验码"));
        existing.setRemark(limit(trim(req.getRemark()), 255, "备注"));
        invoiceMapper.updateFields(existing);
        log.info("修正发票票面信息：id=" + id + "，invoiceNo=" + invoiceNo
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void verify(Integer id, InvoiceVerifyRequest req) {
        Invoice existing = requireInvoice(id);
        checkAccess(existing);
        if (isUsed(existing)) {
            throw new IllegalArgumentException("发票已被报销单使用，不能修改核验结论");
        }
        if (req == null || req.getVerifyStatus() == null
                || (req.getVerifyStatus() != 1 && req.getVerifyStatus() != 2)) {
            throw new IllegalArgumentException("核验状态只能为 1（核验通过）或 2（核验失败）");
        }
        String remark = trim(req.getRemark());
        if (remark.length() > 255) {
            throw new IllegalArgumentException("核验说明不能超过 255 个字符");
        }
        if (remark.isEmpty()) {
            remark = req.getVerifyStatus() == 1 ? "人工核验通过" : "人工核验不通过";
        }
        invoiceMapper.updateVerify(id, req.getVerifyStatus(), remark);
        log.info("发票人工核验：id=" + id + "，结果=" + req.getVerifyStatus()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        Invoice existing = requireInvoice(id);
        checkAccess(existing);
        if (isUsed(existing) || (existing.getClaimId() != null && existing.getClaimId() > 0)) {
            throw new IllegalArgumentException("发票已被报销单使用，不能删除");
        }
        invoiceItemMapper.logicalDeleteByInvoiceId(id);
        invoiceMapper.logicalDelete(id);
        log.info("删除发票：id=" + id + "，invoiceNo=" + existing.getInvoiceNo()
                + "，操作人=" + ThreadLocalUtil.getCurrentUserId());
    }

    @Override
    public DuplicateCheckVo duplicateCheck(String invoiceNo, Integer excludeClaimId) {
        String no = trim(invoiceNo);
        if (no.isEmpty()) {
            throw new IllegalArgumentException("请输入要校验的发票号码");
        }
        if (no.length() > 32) {
            throw new IllegalArgumentException("发票号码格式不正确");
        }
        ClaimRef ref = expenseItemMapper.findDuplicateClaim(no, excludeClaimId);
        Invoice inPool = invoiceMapper.findByInvoiceNo(no);
        if (ref == null && inPool != null && inPool.getDataDeleteFlag() != null && inPool.getDataDeleteFlag() == 0) {
            if (inPool.getClaimId() != null && inPool.getClaimId() > 0
                    && !Objects.equals(inPool.getClaimId(), excludeClaimId)) {
                ExpenseClaim claim = expenseClaimMapper.findById(inPool.getClaimId());
                if (claim != null && !Objects.equals(claim.getStatus(), 8)) {
                    ref = new ClaimRef();
                    ref.setId(claim.getId());
                    ref.setClaimNo(claim.getClaimNo());
                }
            }
        }
        DuplicateCheckVo vo = new DuplicateCheckVo();
        vo.setInvoiceNo(no);
        if (ref != null) {
            vo.setDuplicated(true);
            vo.setClaimId(ref.getId());
            vo.setClaimNo(ref.getClaimNo());
            vo.setMessage("该发票已被报销单 " + ref.getClaimNo() + " 使用");
        } else {
            vo.setDuplicated(false);
            boolean existsUnused = inPool != null && inPool.getDataDeleteFlag() != null
                    && inPool.getDataDeleteFlag() == 0
                    && (inPool.getClaimId() == null || inPool.getClaimId() == 0);
            vo.setMessage(existsUnused ? "未发现重复报销，但该发票已在发票池中（未使用）" : "未发现重复报销记录");
        }
        return vo;
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    private Invoice requireInvoice(Integer id) {
        Invoice invoice = id == null ? null : invoiceMapper.findById(id);
        if (invoice == null) {
            throw new IllegalArgumentException("发票不存在");
        }
        return invoice;
    }

    private boolean isUsed(Invoice invoice) {
        return (invoice.getUseFlag() != null && invoice.getUseFlag() != 0)
                || (invoice.getClaimId() != null && invoice.getClaimId() > 0);
    }

    private void checkAccess(Invoice invoice) {
        DataScopeFilter filter = dataScopeService.currentFilter();
        if (filter.isAll()) {
            return;
        }
        Integer userId = ThreadLocalUtil.getCurrentUserId();
        if (userId != null && Objects.equals(userId, invoice.getUploaderId())) {
            return;
        }
        if (invoice.getClaimId() != null && invoice.getClaimId() > 0) {
            ExpenseClaim claim = expenseClaimMapper.findById(invoice.getClaimId());
            if (claim != null) {
                if (filter.getCompanyIds().contains(claim.getCompanyId())
                        || filter.getDeptIds().contains(claim.getDeptId())
                        || (filter.isSelfOnly() && Objects.equals(userId, claim.getApplicantId()))) {
                    return;
                }
            }
        }
        throw new ForbiddenException("无权访问该发票（不在当前用户的数据权限范围内）");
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

    private String buildDuplicateMessage(Invoice existing, String invoiceNo) {
        if (existing.getDataDeleteFlag() != null && existing.getDataDeleteFlag() == 1) {
            return "发票号码 " + invoiceNo + " 与已删除的发票记录冲突，无法重复入库";
        }
        if (existing.getClaimId() != null && existing.getClaimId() > 0) {
            ExpenseClaim claim = expenseClaimMapper.findById(existing.getClaimId());
            String claimNo = claim == null ? "#" + existing.getClaimId() : claim.getClaimNo();
            return "发票号码 " + invoiceNo + " 已被报销单 " + claimNo + " 使用，不能重复报销";
        }
        return "发票号码 " + invoiceNo + " 已存在于发票池中";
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
        // 优先取异常链中第一个可读文案，避免 ConnectException 等无消息异常退化成 ClosedChannelException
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

    private static BigDecimal scaleMoney(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String nvlStr(String value) {
        return value == null ? "" : value;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String limit(String value, int max, String label) {
        if (value.length() > max) {
            throw new IllegalArgumentException(label + "不能超过 " + max + " 个字符");
        }
        return value;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
