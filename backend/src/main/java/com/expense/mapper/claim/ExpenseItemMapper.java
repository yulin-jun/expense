package com.expense.mapper.claim;

import com.expense.dto.claim.ClaimRef;
import com.expense.entity.claim.ExpenseItem;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 报销单明细 Mapper。
 */
@Mapper
public interface ExpenseItemMapper {

    @Insert("""
            <script>
            insert into expense_item(
                claim_id, item_no, expense_type, occur_date, amount, tax_amount,
                description, city, invoice_id, invoice_no, invoice_code, invoice_type, invoice_date,
                seller_name, seller_tax_no, buyer_name, invoice_amount, invoice_tax_amount, check_code,
                ocr_status, ocr_confidence, verify_status, create_time, update_time
            ) values
            <foreach collection="items" item="it" separator=",">
                (
                    #{it.claimId}, #{it.itemNo}, #{it.expenseType}, #{it.occurDate}, #{it.amount}, #{it.taxAmount},
                    #{it.description}, #{it.city}, #{it.invoiceId}, #{it.invoiceNo}, #{it.invoiceCode},
                    #{it.invoiceType}, #{it.invoiceDate}, #{it.sellerName}, #{it.sellerTaxNo}, #{it.buyerName},
                    #{it.invoiceAmount}, #{it.invoiceTaxAmount}, #{it.checkCode}, #{it.ocrStatus},
                    #{it.ocrConfidence}, #{it.verifyStatus}, now(), now()
                )
            </foreach>
            </script>
            """)
    int batchInsert(@Param("items") List<ExpenseItem> items);

    @Select("""
            select * from expense_item
            where claim_id = #{claimId} and data_delete_flag = 0
            order by item_no, id
            """)
    List<ExpenseItem> selectByClaimId(Integer claimId);

    /** 修改时整体替换明细：旧行逻辑删除 */
    @Update("""
            update expense_item set data_delete_flag = 1, update_time = now()
            where claim_id = #{claimId} and data_delete_flag = 0
            """)
    int logicalDeleteByClaimId(Integer claimId);

    /** 按发票号查找被其他有效报销单占用的记录（重复报销校验） */
    @Select("""
            <script>
            select c.id, c.claim_no
            from expense_item i
            join expense_claim c on c.id = i.claim_id and c.data_delete_flag = 0
            where i.data_delete_flag = 0
              and i.invoice_no = #{invoiceNo}
              and c.status != 8
            <if test="excludeClaimId != null">
                and c.id != #{excludeClaimId}
            </if>
            limit 1
            </script>
            """)
    ClaimRef findDuplicateClaim(@Param("invoiceNo") String invoiceNo,
                                @Param("excludeClaimId") Integer excludeClaimId);
}
