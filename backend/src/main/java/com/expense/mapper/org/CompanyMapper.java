package com.expense.mapper.org;

import com.expense.dto.org.CompanyOption;
import com.expense.dto.org.CompanyVo;
import com.expense.entity.org.Company;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 公司 Mapper。
 */
@Mapper
public interface CompanyMapper {

    /** 列表筛选条件：page 与 count 共用 */
    String PAGE_WHERE = """
            <where>
                data_delete_flag = 0
                <if test="keyword != null and keyword != ''">
                    and (
                        company_code like concat('%', #{keyword}, '%')
                        or company_name like concat('%', #{keyword}, '%')
                        or contact_person like concat('%', #{keyword}, '%')
                    )
                </if>
                <if test="status != null">
                    and status = #{status}
                </if>
                <if test="ids != null and ids.size() > 0">
                    and id in
                    <foreach collection="ids" item="cid" open="(" separator="," close=")">
                        #{cid}
                    </foreach>
                </if>
            </where>
            """;

    @Select("""
            select id, company_code, company_name, status
            from company
            where data_delete_flag = 0 and status = 0
            order by sort_no, id
            """)
    List<CompanyOption> listOptions();

    /** 全部未删除公司（含停用），供机构管理树使用 */
    @Select("""
            select id, company_code, company_name, status
            from company
            where data_delete_flag = 0
            order by sort_no, id
            """)
    List<CompanyOption> listOptionsAll();

    @Select("select * from company where id = #{id} and data_delete_flag = 0")
    Company findById(Integer id);

    /** 默认排序：取当前最大排序 +1，新建公司时自动分配 */
    @Select("select coalesce(max(sort_no), 0) + 1 from company where data_delete_flag = 0")
    int nextSortNo();

    @Select("select company_name from company where id = #{id} and data_delete_flag = 0")
    String findNameById(Integer id);

    /** 公司编码判重：含已删除公司（唯一索引占用编码） */
    @Select("select id from company where company_code = #{companyCode} limit 1")
    Integer findIdByCode(String companyCode);

    @Select("""
            <script>
            select id, company_code, company_name, contact_person, phone, address,
                   sort_no, status, create_time
            from company
            """ + PAGE_WHERE + """
            order by sort_no, id
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<CompanyVo> page(@Param("keyword") String keyword, @Param("status") Integer status,
                         @Param("ids") List<Integer> ids, @Param("offset") int offset,
                         @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*) from company
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("keyword") String keyword, @Param("status") Integer status,
               @Param("ids") List<Integer> ids);

    @Select("""
            select id, company_code, company_name, contact_person, phone, address,
                   sort_no, status, create_time
            from company
            where id = #{id} and data_delete_flag = 0
            """)
    CompanyVo findVoById(Integer id);

    @Insert("""
            insert into company(
                company_code, company_name, contact_person, phone, address,
                sort_no, status, create_time, update_time
            ) values(
                #{companyCode}, #{companyName}, #{contactPerson}, #{phone}, #{address},
                #{sortNo}, #{status}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Company company);

    @Update("""
            update company
            set company_code = #{companyCode},
                company_name = #{companyName},
                contact_person = #{contactPerson},
                phone = #{phone},
                address = #{address},
                sort_no = #{sortNo},
                status = #{status},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int update(Company company);

    @Update("""
            update company set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);

    /** 公司下未删除的报销单数量（删除公司前校验） */
    @Select("""
            select count(*) from expense_claim
            where data_delete_flag = 0 and company_id = #{companyId}
            """)
    long countClaims(Integer companyId);
}
