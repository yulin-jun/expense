package com.expense.dto.org;

import lombok.Data;

/** 公司分页查询参数 */
@Data
public class CompanyQuery {
    private Integer pageNum = 1;
    private Integer pageSize = 10;
    /** 公司编码 / 公司名称 / 联系人 关键字 */
    private String keyword;
    /** 状态：0启用 1停用 */
    private Integer status;
}
