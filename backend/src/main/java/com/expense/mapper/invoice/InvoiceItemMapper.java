package com.expense.mapper.invoice;

import com.expense.entity.invoice.InvoiceItem;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 发票明细 Mapper。
 */
@Mapper
public interface InvoiceItemMapper {

    @Insert("""
            <script>
            insert into invoice_item(
                invoice_id, item_no, goods_name, spec, unit, quantity,
                unit_price, amount, tax_rate, tax_amount, create_time, update_time
            ) values
            <foreach collection="items" item="it" separator=",">
                (
                    #{it.invoiceId}, #{it.itemNo}, #{it.goodsName}, #{it.spec}, #{it.unit}, #{it.quantity},
                    #{it.unitPrice}, #{it.amount}, #{it.taxRate}, #{it.taxAmount}, now(), now()
                )
            </foreach>
            </script>
            """)
    int batchInsert(@Param("items") List<InvoiceItem> items);

    @Select("""
            select * from invoice_item
            where invoice_id = #{invoiceId} and data_delete_flag = 0
            order by item_no, id
            """)
    List<InvoiceItem> selectByInvoiceId(Integer invoiceId);

    @Update("""
            update invoice_item set data_delete_flag = 1, update_time = now()
            where invoice_id = #{invoiceId} and data_delete_flag = 0
            """)
    int logicalDeleteByInvoiceId(Integer invoiceId);
}
