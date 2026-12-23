package com.expense.mapper.claim;

import com.expense.dto.claim.ClaimQuery;
import com.expense.dto.claim.ClaimVo;
import com.expense.entity.claim.ExpenseClaim;
import com.expense.security.DataScopeFilter;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 报销单主表 Mapper。
 */
@Mapper
public interface ExpenseClaimMapper {

    String PAGE_COLUMNS = """
            c.id, c.claim_no, c.applicant_id, c.applicant_name, c.dept_id, c.company_id,
            c.claim_type, c.title, c.reason, c.total_amount, c.invoice_amount, c.invoice_count,
            c.status, c.audit_result, c.risk_level, c.risk_score, c.hit_rule_count, c.audit_summary,
            c.submit_time, c.audit_time, c.finish_time, c.pay_time, c.pay_amount, c.remark, c.create_time
            """;

    /** 列表筛选条件：page 与 count 共用 */
    String PAGE_WHERE = """
            <where>
                c.data_delete_flag = 0
                <if test="q.claimNo != null and q.claimNo != ''">
                    and c.claim_no like concat('%', #{q.claimNo}, '%')
                </if>
                <if test="q.status != null">
                    and c.status = #{q.status}
                </if>
                <if test="q.claimType != null">
                    and c.claim_type = #{q.claimType}
                </if>
                <if test="q.companyId != null">
                    and c.company_id = #{q.companyId}
                </if>
                <!-- 提交日期：结束日取「小于次日 0 点」，等价于包含结束日全天 -->
                <if test="q.startDate != null and q.startDate != ''">
                    and c.submit_time &gt;= #{q.startDate}
                </if>
                <if test="q.endDate != null and q.endDate != ''">
                    and c.submit_time &lt; date_add(#{q.endDate}, interval 1 day)
                </if>
                <!-- 数据权限：多角色可见范围取并集；1 = 0 兜底，无任何范围时不返回数据 -->
                <if test="f.all == false">
                    and (
                        1 = 0
                        <if test="f.companyIds != null and f.companyIds.size() > 0">
                            or c.company_id in
                            <foreach collection="f.companyIds" item="cid" open="(" separator="," close=")">
                                #{cid}
                            </foreach>
                        </if>
                        <if test="f.deptIds != null and f.deptIds.size() > 0">
                            or c.dept_id in
                            <foreach collection="f.deptIds" item="did" open="(" separator="," close=")">
                                #{did}
                            </foreach>
                        </if>
                        <if test="f.selfOnly">
                            or c.applicant_id = #{f.userId}
                        </if>
                    )
                </if>
            </where>
            """;

    @Insert("""
            insert into expense_claim(
                claim_no, applicant_id, applicant_name, dept_id, company_id, claim_type,
                title, reason, total_amount, invoice_amount, invoice_count, status, audit_result, risk_level,
                risk_score, hit_rule_count, audit_summary, current_node_no, current_approver_id, submit_time,
                audit_time, finish_time, pay_time, pay_amount, remark, create_time, update_time
            ) values(
                #{claimNo}, #{applicantId}, #{applicantName}, #{deptId}, #{companyId}, #{claimType},
                #{title}, #{reason}, #{totalAmount}, #{invoiceAmount}, #{invoiceCount}, #{status}, #{auditResult},
                #{riskLevel}, #{riskScore}, #{hitRuleCount}, #{auditSummary}, #{currentNodeNo}, #{currentApproverId},
                #{submitTime}, #{auditTime}, #{finishTime}, #{payTime}, #{payAmount}, #{remark}, now(), now()
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ExpenseClaim claim);

    @Select("select * from expense_claim where id = #{id} and data_delete_flag = 0")
    ExpenseClaim findById(Integer id);

    /** 当天最大单号（含已删除，唯一索引占用），用于自增生成 BXyyyyMMdd#### */
    @Select("""
            select max(claim_no) from expense_claim
            where claim_no like concat(#{prefix}, '%')
            """)
    String findMaxClaimNoByPrefix(String prefix);

    @Update("""
            update expense_claim
            set title = #{title},
                claim_type = #{claimType},
                company_id = #{companyId},
                reason = #{reason},
                total_amount = #{totalAmount},
                invoice_amount = #{invoiceAmount},
                invoice_count = #{invoiceCount},
                status = #{status},
                audit_result = #{auditResult},
                risk_level = #{riskLevel},
                risk_score = #{riskScore},
                hit_rule_count = #{hitRuleCount},
                audit_summary = #{auditSummary},
                submit_time = #{submitTime},
                audit_time = #{auditTime},
                finish_time = #{finishTime},
                pay_time = #{payTime},
                pay_amount = #{payAmount},
                remark = #{remark},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int update(ExpenseClaim claim);

    @Update("""
            update expense_claim set data_delete_flag = 1, update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int logicalDelete(Integer id);

    /** 单据状态变更（提交机审 / 作废） */
    @Update("""
            update expense_claim
            set status = #{status},
                audit_result = #{auditResult},
                risk_level = #{riskLevel},
                risk_score = #{riskScore},
                hit_rule_count = #{hitRuleCount},
                audit_summary = #{auditSummary},
                submit_time = #{submitTime},
                audit_time = #{auditTime},
                remark = #{remark},
                update_time = now()
            where id = #{id} and data_delete_flag = 0
            """)
    int updateStatus(ExpenseClaim claim);

    @Select("""
            <script>
            select
            """ + PAGE_COLUMNS + """
            from expense_claim c
            """ + PAGE_WHERE + """
            order by c.create_time desc, c.id desc
            limit #{offset}, #{pageSize}
            </script>
            """)
    List<ClaimVo> page(@Param("q") ClaimQuery query, @Param("f") DataScopeFilter filter,
                       @Param("offset") int offset, @Param("pageSize") int pageSize);

    @Select("""
            <script>
            select count(*)
            from expense_claim c
            """ + PAGE_WHERE + """
            </script>
            """)
    long count(@Param("q") ClaimQuery query, @Param("f") DataScopeFilter filter);
}
