package com.expense.mapper.invoice;

import com.expense.entity.invoice.OcrRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

/**
 * OCR 识别记录 Mapper。
 */
@Mapper
public interface OcrRecordMapper {

    @Insert("""
            insert into ocr_record(
                invoice_id, request_id, engine, ocr_type, file_path, field_json,
                raw_result, confidence, cost_ms, status, error_msg, create_time, update_time
            ) values(
                #{invoiceId}, #{requestId}, #{engine}, #{ocrType}, #{filePath}, #{fieldJson},
                #{rawResult}, #{confidence}, #{costMs}, #{status}, #{errorMsg}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(OcrRecord record);

    @Select("select * from ocr_record where id = #{id} and data_delete_flag = 0")
    OcrRecord findById(Integer id);
}
