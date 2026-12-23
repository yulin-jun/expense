package com.expense.mapper.system;

import com.expense.dto.system.MeVo;
import com.expense.dto.system.UserOption;
import com.expense.dto.system.UserQuery;
import com.expense.dto.system.UserRoleView;
import com.expense.dto.system.UserVo;
import com.expense.entity.system.User;
import com.expense.security.DataScopeFilter;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 人员与 user_role 关联 Mapper。
 */
@Mapper
public interface UserMapper {

    /** 列表筛选条件：page 与 count 共用 */
    String PAGE_WHERE = """
            <where>
                u.data_delete_flag = 0
                <if test="q.keyword != null and q.keyword != ''">
                    and (
                        u.username like concat('%', #{q.keyword}, '%')
                        or u.real_name like concat('%', #{q.keyword}, '%')
                        or u.phone like concat('%', #{q.keyword}, '%')
                        or u.employee_no like concat('%', #{q.keyword}, '%')
                    )
                </if>
                <if test="q.status != null">
                    and u.status = #{q.status}
                </if>
                <if test="q.roleId != null">
                    and exists (
                        select 1 from user_role ur
                        where ur.user_id = u.id and ur.role_id = #{q.roleId} and ur.data_delete_flag = 0
                    )
                </if>
                <if test="q.companyId != null">
                    and d.company_id = #{q.companyId}
                </if>
                <if test="q.deptId != null">
                    and u.dept_id in (
                        select d2.id from department d2
                        where d2.data_delete_flag = 0
                          and (
                              d2.id = #{q.deptId}
                              or d2.ancestors like concat('%,', #{q.deptId}, ',%')
                              or d2.ancestors like concat('%,', #{q.deptId})
                          )
                    )
                </if>
                <!-- 数据权限：多角色可见范围取并集；1 = 0 兜底，无任何范围时不返回数据 -->
                <if test="f.all == false">
                    and (
                        1 = 0
                        <if test="f.companyIds != null and f.companyIds.size() > 0">
                            or d.company_id in
                            <foreach collection="f.companyIds" item="cid" open="(" separator="," close=")">
                                #{cid}
                            </foreach>
                        </if>
                        <if test="f.deptIds != null and f.deptIds.size() > 0">
                            or u.dept_id in
                            <foreach collection="f.deptIds" item="did" open="(" separator="," close=")">
                                #{did}
                            </foreach>
                        </if>
                        <if test="f.selfOnly">
                            or u.id = #{f.userId}
                        </if>
                    )
                </if>
            </where>
            """;

    /** 登录用：排除已逻辑删除的账号 */
    @Select("""
            select * from `user`
            where username = #{username} and data_delete_flag = 0
            limit 1
            """)
    User findByUserName(String username);

    /** 唯一性校验：已删除的账号同样占用用户名，需一并判重 */
    @Select("select id from `user` where username = #{username} limit 1")
    Integer findIdByUserName(String username);

    @Select("select * from `user` where id = #{id} and data_delete_flag = 0")
    User findById(Integer id);

    @Update("update `user` set last_login_time = now() where id = #{id}")
    void updateLastLoginTime(Integer id);

    /** 人员下拉（部门负责人选择）：仅返回必要字段，数据范围由服务层过滤 */
    @Select("""
            select u.id, u.username, u.real_name, u.dept_id, d.dept_name,
                   d.company_id, c.company_name
            from `user` u
            left join department d on d.id = u.dept_id and d.data_delete_flag = 0
            left join company c on c.id = d.company_id and c.data_delete_flag = 0
            where u.data_delete_flag = 0
            order by d.company_id, u.dept_id, u.id
            """)
    List<UserOption> listOptions();

    @Select("""
            <script>
            select u.id, u.username, u.real_name, u.employee_no, u.dept_id, d.dept_name,
                   d.company_id, c.company_name,
                   u.position, u.job_level, u.phone, u.email, u.gender, u.status, u.remark,
                   u.last_login_time, u.create_time
            from `user` u
            left join department d on d.id = u.dept_id and d.data_delete_flag = 0
            left join company c on c.id = d.company_id and c.data_delete_flag = 0
            """ + PAGE_WHERE + """
            order by u.id
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<UserVo> page(@Param("q") UserQuery query, @Param("f") DataScopeFilter filter,
                      @Param("offset") int offset, @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*)
            from `user` u
            left join department d on d.id = u.dept_id and d.data_delete_flag = 0
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("q") UserQuery query, @Param("f") DataScopeFilter filter);

    @Insert("""
            insert into `user`(
                username, password, real_name, employee_no, dept_id, position, job_level,
                phone, email, gender, status, remark, create_time, update_time
            ) values(
                #{username}, #{password}, #{realName}, #{employeeNo}, #{deptId}, #{position}, #{jobLevel},
                #{phone}, #{email}, #{gender}, #{status}, #{remark}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    /** 更新基础资料（账号、密码、状态由独立接口维护） */
    @Update("""
            update `user`
            set real_name = #{realName},
                employee_no = #{employeeNo},
                dept_id = #{deptId},
                position = #{position},
                job_level = #{jobLevel},
                phone = #{phone},
                email = #{email},
                gender = #{gender},
                remark = #{remark},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateBasic(User user);

    @Update("""
            update `user` set status = #{status}, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateStatus(@Param("id") Integer id, @Param("status") Integer status);

    @Update("""
            update `user` set password = #{password}, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updatePassword(@Param("id") Integer id, @Param("password") String password);

    @Update("update `user` set data_delete_flag = 1, update_time = now() where id = #{id}")
    int logicalDelete(Integer id);

    /* ------------------------- user_role 关联 ------------------------- */

    @Select("""
            select role_id from user_role
            where user_id = #{userId} and data_delete_flag = 0
            """)
    List<Integer> selectRoleIdsByUserId(Integer userId);

    /** 批量回填列表行的角色 */
    @Select("""
            <script>
            select ur.user_id, ur.role_id, r.role_name
            from user_role ur
            join `role` r on r.id = ur.role_id and r.data_delete_flag = 0
            where ur.data_delete_flag = 0
              and ur.user_id in
              <foreach collection="userIds" item="id" open="(" separator="," close=")">
                  #{id}
              </foreach>
            order by ur.user_id, r.sort_no, r.id
            </script>
            """)
    List<UserRoleView> selectRoleLinks(@Param("userIds") List<Integer> userIds);

    /** 当前用户启用的角色（用于 /user/me） */
    @Select("""
            select r.id, r.role_code, r.role_name
            from user_role ur
            join `role` r on r.id = ur.role_id and r.data_delete_flag = 0 and r.status = 0
            where ur.user_id = #{userId} and ur.data_delete_flag = 0
            order by r.sort_no, r.id
            """)
    List<MeVo.RoleBrief> selectRolesByUserId(Integer userId);

    @Delete("delete from user_role where user_id = #{userId}")
    int deleteUserRoles(Integer userId);

    @Insert("""
            <script>
            insert into user_role(user_id, role_id, create_time, update_time) values
            <foreach collection="roleIds" item="roleId" separator=",">
                (#{userId}, #{roleId}, now(), now())
            </foreach>
            </script>
            """)
    int insertUserRoles(@Param("userId") Integer userId, @Param("roleIds") List<Integer> roleIds);
}
