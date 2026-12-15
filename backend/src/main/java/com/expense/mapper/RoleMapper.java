package com.expense.mapper;

import com.expense.entity.Role;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface RoleMapper {

    /** 全部角色（含停用，列表需展示状态；前端下拉只取启用项） */
    @Select("select * from `role` where data_delete_flag=0 order by sort_no, id")
    List<Role> listAll();

    @Select("select * from `role` where id=#{id} and data_delete_flag=0")
    Role findById(Integer id);

    /** 角色编码判重：含已删除角色（表上有唯一索引） */
    @Select("select id from `role` where role_code=#{roleCode} limit 1")
    Integer findIdByCode(String roleCode);

    @Select("<script>" +
            "select count(*) from `role` where data_delete_flag=0 and id in" +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            "</script>")
    int countByIds(@Param("ids") List<Integer> ids);

    @Insert("insert into `role`(role_code, role_name, data_scope, description, sort_no, status, create_time, update_time)" +
            " values(#{roleCode}, #{roleName}, #{dataScope}, #{description}, #{sortNo}, #{status}, now(), now())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Role role);

    @Update("update `role` set role_code=#{roleCode}, role_name=#{roleName}, data_scope=#{dataScope}," +
            " description=#{description}, sort_no=#{sortNo}, status=#{status}, update_time=now()" +
            " where id=#{id} and data_delete_flag=0")
    int update(Role role);

    @Update("update `role` set data_delete_flag=1, update_time=now() where id=#{id} and data_delete_flag=0")
    int logicalDelete(Integer id);

    /** 角色关联的有效人员数（已删除人员不计） */
    @Select("select count(distinct ur.user_id) from user_role ur" +
            " join `user` u on u.id = ur.user_id and u.data_delete_flag = 0" +
            " where ur.role_id=#{roleId} and ur.data_delete_flag=0")
    int countUsersByRoleId(Integer roleId);

    /* ------------------------- role_permission 关联 ------------------------- */

    @Select("select perm_id from role_permission where role_id=#{roleId} and data_delete_flag=0")
    List<Integer> selectPermIdsByRoleId(Integer roleId);

    @Delete("delete from role_permission where role_id=#{roleId}")
    int deleteRolePerms(Integer roleId);

    @Insert("<script>" +
            "insert into role_permission(role_id, perm_id, create_time, update_time) values" +
            "<foreach collection='permIds' item='permId' separator=','>" +
            "(#{roleId}, #{permId}, now(), now())" +
            "</foreach>" +
            "</script>")
    int insertRolePerms(@Param("roleId") Integer roleId, @Param("permIds") List<Integer> permIds);

    @Delete("delete from user_role where role_id=#{roleId}")
    int deleteUserRolesByRoleId(Integer roleId);
}
