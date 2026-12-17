package com.expense.service;

import com.expense.dto.DuplicateCheckVo;
import com.expense.dto.InvoiceOcrVo;
import com.expense.dto.InvoiceQuery;
import com.expense.dto.InvoiceUpdateRequest;
import com.expense.dto.InvoiceVerifyRequest;
import com.expense.dto.InvoiceVo;
import com.expense.dto.PageResult;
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
