package com.expense.dto.org;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/** 公司分页列表行 */
@Data
public class CompanyVo {
    private Integer id;
    private String companyCode;
    private String companyName;
    private String contactPerson;
    private String phone;
    private String address;
    private Integer sortNo;
    /** 0启用 1停用 */
    private Integer status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
