package com.expense.mapper.invoice;

import com.expense.dto.claim.ClaimRef;
import com.expense.entity.invoice.Invoice;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 发票 Mapper：发票仅随报销单上传并关联，不再提供发票池分页查询。
 */
@Mapper
public interface InvoiceMapper {

    @Insert("""
            insert into invoice(
                invoice_no, invoice_code, invoice_type, invoice_date, buyer_name, buyer_tax_no,
                seller_name, seller_tax_no, total_amount, tax_amount, without_tax_amount, check_code, machine_no,
                file_path, file_type, file_md5, ocr_status, ocr_confidence, ocr_time, verify_status, verify_time,
                verify_remark, claim_id, uploader_id, use_flag, duplicate_flag, remark, create_time, update_time
            ) values(
                #{invoiceNo}, #{invoiceCode}, #{invoiceType}, #{invoiceDate}, #{buyerName}, #{buyerTaxNo},
                #{sellerName}, #{sellerTaxNo}, #{totalAmount}, #{taxAmount}, #{withoutTaxAmount}, #{checkCode},
                #{machineNo}, #{filePath}, #{fileType}, #{fileMd5}, #{ocrStatus}, #{ocrConfidence}, #{ocrTime},
                #{verifyStatus}, #{verifyTime}, #{verifyRemark}, #{claimId}, #{uploaderId}, #{useFlag},
                #{duplicateFlag}, #{remark}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Invoice invoice);

    /** 异步识别完成后回写识别信息与核验结果 */
    @Update("""
            update invoice set
                invoice_no = #{invoiceNo}, invoice_type = #{invoiceType}, invoice_date = #{invoiceDate},
                ocr_status = #{ocrStatus}, ocr_confidence = #{ocrConfidence}, ocr_time = #{ocrTime},
                verify_status = #{verifyStatus}, verify_time = #{verifyTime}, verify_remark = #{verifyRemark},
                duplicate_flag = #{duplicateFlag}, remark = #{remark}, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateOcrResult(Invoice invoice);

    /** 认领待识别发票：仅关联到该报销单且待识别的发票可认领，避免重复识别 */
    @Update("""
            update invoice set ocr_status = 1, update_time = now()
            where id = #{id} and claim_id = #{claimId} and ocr_status = 0 and data_delete_flag = 0
            """)
    int claimForRecognize(@Param("id") Integer id, @Param("claimId") Integer claimId);

    @Select("select * from invoice where id = #{id} and data_delete_flag = 0")
    Invoice findById(Integer id);

    @Select("""
            select * from invoice
            where file_md5 = #{fileMd5} and data_delete_flag = 0
            limit 1
            """)
    Invoice findByFileMd5(String fileMd5);

    @Select("""
            select * from invoice
            where claim_id = #{claimId} and data_delete_flag = 0
            order by id
            """)
    List<Invoice> selectByClaimId(Integer claimId);

    /** 其他未作废报销单是否已占用该发票号码 */
    @Select("""
            select count(*)
            from invoice i
            join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            where i.data_delete_flag = 0 and i.invoice_no = #{invoiceNo}
              and i.claim_id > 0 and c.status <> 8
              and i.claim_id <> ifnull(#{excludeClaimId}, 0)
            """)
    int countOtherActiveUsage(@Param("invoiceNo") String invoiceNo, @Param("excludeClaimId") Integer excludeClaimId);

    /** 查询已使用该发票号码的其他报销单 */
    @Select("""
            select c.id, c.claim_no
            from invoice i
            join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            where i.data_delete_flag = 0 and i.invoice_no = #{invoiceNo}
              and i.claim_id > 0 and c.status <> 8
              and i.claim_id <> ifnull(#{excludeClaimId}, 0)
            order by c.id
            limit 1
            """)
    ClaimRef findDuplicateClaim(@Param("invoiceNo") String invoiceNo,
                                @Param("excludeClaimId") Integer excludeClaimId);

    /** 查询其他有效报销单已占用的发票号码（规则引擎 claim_history.invoice_no 上下文） */
    @Select("""
            select distinct i.invoice_no
            from invoice i
            join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            where i.data_delete_flag = 0 and i.invoice_no is not null and i.invoice_no <> ''
              and i.claim_id > 0 and c.status <> 8
              and i.claim_id <> ifnull(#{excludeClaimId}, 0)
            """)
    List<String> selectUsedInvoiceNos(@Param("excludeClaimId") Integer excludeClaimId);

    /** 关联到报销单：仅未占用、未作废的发票可关联 */
    @Update("""
            update invoice set claim_id = #{claimId}, use_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0 and claim_id = 0 and use_flag = 0
            """)
    int linkToClaim(@Param("id") Integer id, @Param("claimId") Integer claimId);

    /** 取消报销单关联：修改 / 删除 / 作废时释放发票 */
    @Update("""
            update invoice set claim_id = 0, use_flag = 0, update_time = now()
            where claim_id = #{claimId} and data_delete_flag = 0 and use_flag = 1
            """)
    int releaseByClaimId(Integer claimId);

    @Update("""
            update invoice set duplicate_flag = #{flag}, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateDuplicateFlag(@Param("id") Integer id, @Param("flag") Integer flag);

    @Update("""
            update invoice set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);
}
