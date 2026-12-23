package com.expense.service.invoice;

import com.expense.dto.invoice.DuplicateCheckVo;
import com.expense.dto.invoice.InvoiceOcrVo;
import com.expense.dto.invoice.InvoiceQuery;
import com.expense.dto.invoice.InvoiceUpdateRequest;
import com.expense.dto.invoice.InvoiceVerifyRequest;
import com.expense.dto.invoice.InvoiceVo;
import com.expense.dto.common.PageResult;
import org.springframework.web.multipart.MultipartFile;

/** 发票池、OCR 识别与核验 */
public interface InvoiceService {

    PageResult<InvoiceVo> page(InvoiceQuery query);

    InvoiceVo detail(Integer id);

    InvoiceOcrVo upload(MultipartFile file);

    InvoiceVo ocrResult(Integer ocrId);

    void update(Integer id, InvoiceUpdateRequest req);

    void verify(Integer id, InvoiceVerifyRequest req);

    void delete(Integer id);

    DuplicateCheckVo duplicateCheck(String invoiceNo, Integer excludeClaimId);
}
