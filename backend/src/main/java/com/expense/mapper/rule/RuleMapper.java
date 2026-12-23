package com.expense.mapper.rule;

import com.expense.entity.rule.Rule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 审核规则 Mapper。
 */
@Mapper
public interface RuleMapper {

    @Select("""
            <script>
            select * from rule
            where data_delete_flag = 0
              and rule_code in
              <foreach collection="codes" item="code" open="(" separator="," close=")">
                  #{code}
              </foreach>
            order by priority, id
            </script>
            """)
    List<Rule> selectByCodes(@Param("codes") List<String> codes);
}
