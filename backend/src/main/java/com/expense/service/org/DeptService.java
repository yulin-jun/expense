package com.expense.service.org;

import com.expense.dto.org.DeptSaveRequest;
import com.expense.dto.org.DeptVo;
import com.expense.entity.org.Department;

/** 部门管理（机构树中的部门节点增删改查） */
public interface DeptService {

    DeptVo detail(Integer id);

    Department create(DeptSaveRequest req);

    void update(Integer id, DeptSaveRequest req);

    void delete(Integer id);
}
