package com.expense.mapper.invoice;

import com.expense.dto.invoice.InvoiceQuery;
import com.expense.dto.invoice.InvoiceVo;
import com.expense.entity.invoice.Invoice;
import com.expense.security.DataScopeFilter;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 发票池 Mapper。
 */
@Mapper
public interface InvoiceMapper {

    String PAGE_COLUMNS = """
            i.id, i.invoice_no, i.invoice_code, i.invoice_type, i.invoice_date, i.buyer_name,
            i.seller_name, i.total_amount, i.tax_amount, i.without_tax_amount, i.check_code,
            i.file_type, i.ocr_status, i.ocr_confidence, i.ocr_time, i.verify_status, i.verify_time,
            i.verify_remark, i.claim_id, c.claim_no, i.uploader_id, i.use_flag, i.duplicate_flag,
            i.remark, i.create_time
            """;

    /** 列表筛选条件：page 与 count 共用 */
    String PAGE_WHERE = """
            <where>
                i.data_delete_flag = 0
                <if test="q.invoiceNo != null and q.invoiceNo != ''">
                    and i.invoice_no like concat('%', #{q.invoiceNo}, '%')
                </if>
                <if test="q.invoiceType != null">
                    and i.invoice_type = #{q.invoiceType}
                </if>
                <if test="q.useFlag != null">
                    and i.use_flag = #{q.useFlag}
                </if>
                <if test="q.ocrStatus != null">
                    and i.ocr_status = #{q.ocrStatus}
                </if>
                <if test="q.verifyStatus != null">
                    and i.verify_status = #{q.verifyStatus}
                </if>
                <!-- 数据权限：本人上传的发票，或关联报销单在可见公司/部门范围内 -->
                <if test="f.all == false">
                    and (
                        i.uploader_id = #{f.userId}
                        <if test="f.companyIds != null and f.companyIds.size() > 0">
                            or c.company_id in
                            <foreach collection="f.companyIds" item="cid" open="(" separator="," close=")">
                                #{cid}
                            </foreach>
                        </if>
                        <if test="f.deptIds != null and f.deptIds.size() > 0">
                            or c.dept_id in
                            <foreach collection="f.deptIds" item="did" open="(" separator="," close=")">
                                #{did}
                            </foreach>
                        </if>
                    )
                </if>
            </where>
            """;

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

    @Select("select * from invoice where id = #{id} and data_delete_flag = 0")
    Invoice findById(Integer id);

    /** 按发票号码查询（含已删除，唯一索引占用发票号） */
    @Select("select * from invoice where invoice_no = #{invoiceNo} limit 1")
    Invoice findByInvoiceNo(String invoiceNo);

    @Select("""
            select * from invoice
            where file_md5 = #{fileMd5} and data_delete_flag = 0
            limit 1
            """)
    Invoice findByFileMd5(String fileMd5);

    @Select("""
            select i.*, c.claim_no
            from invoice i
            left join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            where i.id = #{id} and i.data_delete_flag = 0
            """)
    InvoiceVo findVoById(Integer id);

    @Update("""
            update invoice
            set invoice_no = #{invoiceNo},
                invoice_code = #{invoiceCode},
                invoice_type = #{invoiceType},
                invoice_date = #{invoiceDate},
                buyer_name = #{buyerName},
                buyer_tax_no = #{buyerTaxNo},
                seller_name = #{sellerName},
                seller_tax_no = #{sellerTaxNo},
                total_amount = #{totalAmount},
                tax_amount = #{taxAmount},
                without_tax_amount = #{withoutTaxAmount},
                check_code = #{checkCode},
                machine_no = #{machineNo},
                remark = #{remark},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateFields(Invoice invoice);

    /** 人工核验结论 */
    @Update("""
            update invoice
            set verify_status = #{verifyStatus},
                verify_remark = #{verifyRemark},
                verify_time = now(),
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateVerify(@Param("id") Integer id, @Param("verifyStatus") Integer verifyStatus,
                     @Param("verifyRemark") String verifyRemark);

    /** 关联到报销单：仅未使用、未关联的发票可占用 */
    @Update("""
            update invoice set claim_id = #{claimId}, use_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0 and claim_id = 0 and use_flag = 0
            """)
    int linkToClaim(@Param("id") Integer id, @Param("claimId") Integer claimId);

    /** 取消报销单关联：修改 / 删除 / 作废时释放发票回发票池 */
    @Update("""
            update invoice set claim_id = 0, use_flag = 0, update_time = now()
            where claim_id = #{claimId} and data_delete_flag = 0 and use_flag = 1
            """)
    int releaseByClaimId(Integer claimId);

    @Update("""
            update invoice set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);

    @Select("""
            <script>
            select
            """ + PAGE_COLUMNS + """
            from invoice i
            left join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            """ + PAGE_WHERE + """
            order by i.create_time desc, i.id desc
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<InvoiceVo> page(@Param("q") InvoiceQuery query, @Param("f") DataScopeFilter filter,
                         @Param("offset") int offset, @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*)
            from invoice i
            left join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("q") InvoiceQuery query, @Param("f") DataScopeFilter filter);
}
