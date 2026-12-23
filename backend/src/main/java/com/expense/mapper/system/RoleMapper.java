package com.expense.mapper.system;

import com.expense.entity.system.Role;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 角色与 role_permission / user_role 关联 Mapper。
 */
@Mapper
public interface RoleMapper {

    /** 全部角色（含停用，列表需展示状态；前端下拉只取启用项） */
    @Select("select * from `role` where data_delete_flag = 0 order by sort_no, id")
    List<Role> listAll();

    @Select("select * from `role` where id = #{id} and data_delete_flag = 0")
    Role findById(Integer id);

    /** 角色编码判重：含已删除角色（表上有唯一索引） */
    @Select("select id from `role` where role_code = #{roleCode} limit 1")
    Integer findIdByCode(String roleCode);

    @Select("""
            <script>
            select count(*) from `role`
            where data_delete_flag = 0
              and id in
              <foreach collection="ids" item="id" open="(" separator="," close=")">
                  #{id}
              </foreach>
            </script>
            """)
    int countByIds(@Param("ids") List<Integer> ids);

    @Insert("""
            insert into `role`(
                role_code, role_name, data_scope, scope_company_id, scope_dept_id,
                description, sort_no, status, create_time, update_time
            ) values(
                #{roleCode}, #{roleName}, #{dataScope}, #{scopeCompanyId}, #{scopeDeptId},
                #{description}, #{sortNo}, #{status}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Role role);

    @Update("""
            update `role`
            set role_code = #{roleCode},
                role_name = #{roleName},
                data_scope = #{dataScope},
                scope_company_id = #{scopeCompanyId},
                scope_dept_id = #{scopeDeptId},
                description = #{description},
                sort_no = #{sortNo},
                status = #{status},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int update(Role role);

    /** 用户通过启用角色获得的数据权限角色（用于合并数据范围） */
    @Select("""
            select r.*
            from `role` r
            join user_role ur on ur.role_id = r.id and ur.data_delete_flag = 0
            where ur.user_id = #{userId}
              and r.data_delete_flag = 0
              and r.status = 0
            order by r.sort_no, r.id
            """)
    List<Role> selectEnabledRolesByUserId(Integer userId);

    @Update("""
            update `role` set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);

    /** 角色关联的有效人员数（已删除人员不计） */
    @Select("""
            select count(distinct ur.user_id)
            from user_role ur
            join `user` u on u.id = ur.user_id and u.data_delete_flag = 0
            where ur.role_id = #{roleId} and ur.data_delete_flag = 0
            """)
    int countUsersByRoleId(Integer roleId);

    /* ------------------------- role_permission 关联 ------------------------- */

    @Select("""
            select perm_id from role_permission
            where role_id = #{roleId} and data_delete_flag = 0
            """)
    List<Integer> selectPermIdsByRoleId(Integer roleId);

    @Delete("delete from role_permission where role_id = #{roleId}")
    int deleteRolePerms(Integer roleId);

    @Insert("""
            <script>
            insert into role_permission(role_id, perm_id, create_time, update_time) values
            <foreach collection="permIds" item="permId" separator=",">
                (#{roleId}, #{permId}, now(), now())
            </foreach>
            </script>
            """)
    int insertRolePerms(@Param("roleId") Integer roleId, @Param("permIds") List<Integer> permIds);

    @Delete("delete from user_role where role_id = #{roleId}")
    int deleteUserRolesByRoleId(Integer roleId);
}
