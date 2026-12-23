package com.expense.service.org;

import com.expense.dto.org.CompanyOption;
import com.expense.dto.org.CompanyQuery;
import com.expense.dto.org.CompanySaveRequest;
import com.expense.dto.org.CompanyVo;
import com.expense.dto.common.PageResult;
import com.expense.entity.org.Company;

import java.util.List;

/** 公司维护：报销按公司整体归集，查询与维护受数据权限约束 */
public interface CompanyService {

    PageResult<CompanyVo> page(CompanyQuery query);

    CompanyVo detail(Integer id);

    Company create(CompanySaveRequest req);

    void update(Integer id, CompanySaveRequest req);

    void delete(Integer id);

    /** 公司下拉选项（按当前用户数据权限过滤） */
    List<CompanyOption> listOptions();
}
