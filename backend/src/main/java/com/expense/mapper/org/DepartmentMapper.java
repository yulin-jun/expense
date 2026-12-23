package com.expense.mapper.org;

import com.expense.dto.org.DeptOption;
import com.expense.dto.org.DeptVo;
import com.expense.entity.org.Department;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 部门 Mapper。
 */
@Mapper
public interface DepartmentMapper {

    /** 部门下拉：可按公司过滤，仅启用且未删除，带所属公司名称 */
    @Select("""
            <script>
            select d.id, d.dept_code, d.dept_name, d.company_id, d.parent_id, d.status, c.company_name
            from department d
            left join company c on c.id = d.company_id and c.data_delete_flag = 0
            where d.data_delete_flag = 0 and d.status = 0
            <if test="companyId != null">
                and d.company_id = #{companyId}
            </if>
            order by d.sort_no, d.id
            </script>
            """)
    List<DeptOption> listOptions(@Param("companyId") Integer companyId);

    /** 全部未删除部门（含停用），供机构管理树使用 */
    @Select("""
            <script>
            select d.id, d.dept_code, d.dept_name, d.company_id, d.parent_id, d.status, c.company_name
            from department d
            left join company c on c.id = d.company_id and c.data_delete_flag = 0
            where d.data_delete_flag = 0
            <if test="companyId != null">
                and d.company_id = #{companyId}
            </if>
            order by d.sort_no, d.id
            </script>
            """)
    List<DeptOption> listOptionsAll(@Param("companyId") Integer companyId);

    @Select("select * from department where id = #{id} and data_delete_flag = 0")
    Department findById(Integer id);

    /** 默认排序：同公司同上级部门下取最大排序 +1，新建或移动部门时自动分配 */
    @Select("""
            select coalesce(max(sort_no), 0) + 1
            from department
            where data_delete_flag = 0
              and company_id = #{companyId}
              and parent_id = #{parentId}
            """)
    int nextSortNo(@Param("companyId") Integer companyId, @Param("parentId") Integer parentId);

    @Select("select dept_name from department where id = #{id} and data_delete_flag = 0")
    String findNameById(Integer id);

    /** 部门编码判重：含已删除部门（唯一索引占用编码） */
    @Select("select id from department where dept_code = #{deptCode} limit 1")
    Integer findIdByCode(String deptCode);

    @Select("""
            select d.id, d.dept_code, d.dept_name, d.company_id, c.company_name,
                   d.parent_id, pd.dept_name as parent_name, d.ancestors,
                   d.leader_id, u.real_name as leader_name, d.phone, d.sort_no, d.status, d.create_time
            from department d
            left join company c on c.id = d.company_id and c.data_delete_flag = 0
            left join department pd on pd.id = d.parent_id and pd.data_delete_flag = 0
            left join `user` u on u.id = d.leader_id and u.data_delete_flag = 0
            where d.id = #{id} and d.data_delete_flag = 0
            """)
    DeptVo findVoById(Integer id);

    /** 部门及其全部下级部门ID（依据 ancestors 路径匹配） */
    @Select("""
            select id from department
            where data_delete_flag = 0
              and (
                  id = #{deptId}
                  or ancestors like concat('%,', #{deptId}, ',%')
                  or ancestors like concat('%,', #{deptId})
              )
            """)
    List<Integer> listSubtreeIds(Integer deptId);

    /** 公司下未删除的部门数量（删除公司前校验） */
    @Select("""
            select count(*) from department
            where data_delete_flag = 0 and company_id = #{companyId}
            """)
    long countByCompanyId(Integer companyId);

    /** 直接下级部门数量（删除部门前校验） */
    @Select("""
            select count(*) from department
            where data_delete_flag = 0 and parent_id = #{deptId}
            """)
    long countChildren(Integer deptId);

    /** 部门下未删除的人员数量（删除部门前校验） */
    @Select("""
            select count(*) from `user`
            where data_delete_flag = 0 and dept_id = #{deptId}
            """)
    long countUsers(Integer deptId);

    @Insert("""
            insert into department(
                dept_code, dept_name, company_id, parent_id, ancestors,
                leader_id, phone, sort_no, status, create_time, update_time
            ) values(
                #{deptCode}, #{deptName}, #{companyId}, #{parentId}, #{ancestors},
                #{leaderId}, #{phone}, #{sortNo}, #{status}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Department department);

    @Update("""
            update department
            set dept_code = #{deptCode},
                dept_name = #{deptName},
                company_id = #{companyId},
                parent_id = #{parentId},
                ancestors = #{ancestors},
                leader_id = #{leaderId},
                phone = #{phone},
                sort_no = #{sortNo},
                status = #{status},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int update(Department department);

    /** 部门移动后同步更新全部子孙部门的祖级路径与所属公司 */
    @Update("""
            update department
            set ancestors = concat(#{newSelfPath}, substring(ancestors, char_length(#{oldSelfPath}) + 1)),
                company_id = #{companyId},
                update_time = now()
            where data_delete_flag = 0
              and (
                  ancestors = #{oldSelfPath}
                  or ancestors like concat(#{oldSelfPath}, ',%')
              )
            """)
    int updateSubtreePath(@Param("oldSelfPath") String oldSelfPath,
                          @Param("newSelfPath") String newSelfPath,
                          @Param("companyId") Integer companyId);

    @Update("""
            update department set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);
}
