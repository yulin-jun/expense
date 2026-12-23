package com.expense.mapper.rule;

import com.expense.entity.rule.ExpenseStandard;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 费用标准 Mapper。
 */
@Mapper
public interface ExpenseStandardMapper {

    String PAGE_WHERE = """
            <where>
                data_delete_flag = 0
                <if test="keyword != null and keyword != ''">
                    and (
                        standard_code like concat('%', #{keyword}, '%')
                        or standard_name like concat('%', #{keyword}, '%')
                    )
                </if>
                <if test="claimType != null">
                    and claim_type = #{claimType}
                </if>
                <if test="expenseType != null">
                    and expense_type = #{expenseType}
                </if>
                <if test="cityLevel != null">
                    and city_level = #{cityLevel}
                </if>
                <if test="status != null">
                    and status = #{status}
                </if>
            </where>
            """;

    @Select("""
            <script>
            select * from expense_standard
            """ + PAGE_WHERE + """
            order by id
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<ExpenseStandard> page(@Param("keyword") String keyword, @Param("claimType") Integer claimType,
                               @Param("expenseType") Integer expenseType, @Param("cityLevel") Integer cityLevel,
                               @Param("status") Integer status, @Param("offset") int offset,
                               @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*) from expense_standard
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("keyword") String keyword, @Param("claimType") Integer claimType,
               @Param("expenseType") Integer expenseType, @Param("cityLevel") Integer cityLevel,
               @Param("status") Integer status);

    @Select("select * from expense_standard where id = #{id} and data_delete_flag = 0")
    ExpenseStandard findById(Integer id);

    /** 标准编码判重：含已删除标准（唯一索引占用编码） */
    @Select("select id from expense_standard where standard_code = #{standardCode} limit 1")
    Integer findIdByCode(String standardCode);

    @Insert("""
            insert into expense_standard(
                standard_code, standard_name, claim_type, expense_type, job_level, city_level,
                limit_amount, limit_unit, exceed_ratio, effective_date, expire_date, status, remark,
                data_delete_flag, create_time, update_time
            ) values(
                #{standardCode}, #{standardName}, #{claimType}, #{expenseType}, #{jobLevel}, #{cityLevel},
                #{limitAmount}, #{limitUnit}, #{exceedRatio}, #{effectiveDate}, #{expireDate}, #{status}, #{remark},
                0, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ExpenseStandard standard);

    @Update("""
            update expense_standard
            set standard_code = #{standardCode},
                standard_name = #{standardName},
                claim_type = #{claimType},
                expense_type = #{expenseType},
                job_level = #{jobLevel},
                city_level = #{cityLevel},
                limit_amount = #{limitAmount},
                limit_unit = #{limitUnit},
                exceed_ratio = #{exceedRatio},
                effective_date = #{effectiveDate},
                expire_date = #{expireDate},
                status = #{status},
                remark = #{remark},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int update(ExpenseStandard standard);

    @Update("""
            update expense_standard set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);

    /**
     * 按四元组匹配当前生效标准：精确匹配优先，其次不限（0），同类取 id 最小的一条。
     * jobLevel 为空时只匹配不限职级的标准。
     */
    @Select("""
            <script>
            select * from expense_standard
            where data_delete_flag = 0 and status = 0
              and (claim_type = 0 or claim_type = #{claimType})
              and (expense_type = 0 or expense_type = #{expenseType})
              and (city_level = 0 or city_level = #{cityLevel})
              <choose>
                <when test="jobLevel != null and jobLevel != ''">
                  and (job_level = '0' or job_level = #{jobLevel})
                </when>
                <otherwise>
                  and job_level = '0'
                </otherwise>
              </choose>
              and effective_date &lt;= curdate()
              and (expire_date is null or expire_date &gt;= curdate())
            order by
              (claim_type = #{claimType}) desc,
              (expense_type = #{expenseType}) desc,
              (city_level = #{cityLevel}) desc,
              (job_level = #{jobLevel}) desc,
              id
            limit 1
            </script>
            """)
    ExpenseStandard match(@Param("claimType") Integer claimType, @Param("expenseType") Integer expenseType,
                          @Param("jobLevel") String jobLevel, @Param("cityLevel") Integer cityLevel);
}
