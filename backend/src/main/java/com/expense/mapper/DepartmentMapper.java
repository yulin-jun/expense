package com.expense.mapper;

import com.expense.dto.DeptOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface DepartmentMapper {

    @Select("select id, dept_code, dept_name from department" +
            " where data_delete_flag=0 and status=0 order by sort_no, id")
    List<DeptOption> listOptions();

    @Select("select dept_name from department where id=#{id} and data_delete_flag=0")
    String findNameById(Integer id);
}
