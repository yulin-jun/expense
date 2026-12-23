package com.expense.dto.org;

import lombok.Data;

/** 公司下拉项 */
@Data
public class CompanyOption {
    private Integer id;
    private String companyCode;
    private String companyName;
    /** 0启用 1停用 */
    private Integer status;
}
