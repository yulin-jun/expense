package com.expense.service.invoice;

import com.expense.dto.invoice.InvoiceOcrVo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 发票上传与异步识别 */
public interface InvoiceService {

    /** 仅保存文件并落库（待识别），不立即识别 */
    InvoiceOcrVo upload(MultipartFile file);

    /** 报销单保存后，由后台线程池识别指定发票（仅处理待识别的） */
    void triggerRecognize(Integer claimId, List<Integer> invoiceIds);
}
