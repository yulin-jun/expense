package com.expense.mapper.system;

import com.expense.entity.system.Permission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限 Mapper。
 */
@Mapper
public interface PermissionMapper {

    /** 全部启用且未删除的权限（按排序） */
    @Select("""
            select * from permission
            where data_delete_flag = 0 and status = 0
            order by sort_no, id
            """)
    List<Permission> listAll();

    /** 用户通过启用角色获得的权限标识合集 */
    @Select("""
            select distinct p.perm_code
            from user_role ur
            join `role` r on r.id = ur.role_id and r.data_delete_flag = 0 and r.status = 0
            join role_permission rp on rp.role_id = r.id and rp.data_delete_flag = 0
            join permission p on p.id = rp.perm_id and p.data_delete_flag = 0 and p.status = 0
            where ur.user_id = #{userId} and ur.data_delete_flag = 0
            """)
    List<String> selectCodesByUserId(Integer userId);

    @Select("""
            <script>
            select count(*) from permission
            where data_delete_flag = 0
              and id in
              <foreach collection="ids" item="id" open="(" separator="," close=")">
                  #{id}
              </foreach>
            </script>
            """)
    int countByIds(@Param("ids") List<Integer> ids);
}
