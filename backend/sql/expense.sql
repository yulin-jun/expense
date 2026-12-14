-- =====================================================================================
-- 基于规则引擎的企业费用报销审核系统 —— 数据库表结构
-- -------------------------------------------------------------------------------------
-- 数据库：expense          方言：MySQL 8.0+        引擎：InnoDB        字符集：utf8mb4
-- 主键策略：int unsigned 自增（与 BaseEntity.id 的 Java Integer 类型对齐）
-- 公共字段：id / data_delete_flag / create_time / update_time（对应 BaseEntity 四个属性）
-- 外键策略：逻辑外键（应用层维护），不使用物理 FOREIGN KEY
-- 金额规范：一律 decimal，禁止 float/double；比例类字段 decimal(5,2)
-- 命名规范：表名不带前缀，统一小写下划线（user/role/rule/permission/project/invoice
--           均为 MySQL 非保留字，DDL 内统一加反引号，SQL 中建议保持一致）
-- 共 19 张表，分 8 组：组织权限 / 项目 / 报销单据 / 费用标准 / 发票识别 / 规则引擎 / 审批流程 / 日志
-- =====================================================================================

-- 【执行说明】
--   首次执行：直接运行本脚本。
--   重复执行：先执行 DROP DATABASE `expense`; 再运行本脚本。
--              （未内置 DROP DATABASE，避免误清已有数据）
CREATE DATABASE IF NOT EXISTS `expense` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `expense`;

SET NAMES utf8mb4;

-- =====================================================================================
-- 一、组织与权限（6 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 1. 部门表：支撑"部门负责人审批"与"部门数据权限"两级流转
-- ------------------------------------------------------------------------------------
CREATE TABLE `department` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `dept_code`        varchar(32)  NOT NULL                            COMMENT '部门编码',
  `dept_name`        varchar(64)  NOT NULL                            COMMENT '部门名称',
  `parent_id`        int unsigned NOT NULL DEFAULT 0                  COMMENT '上级部门ID，0表示顶级',
  `ancestors`        varchar(255) NOT NULL DEFAULT '0'                COMMENT '祖级路径，如 0,1,3，用于子树查询',
  `leader_id`        int unsigned NOT NULL DEFAULT 0                  COMMENT '部门负责人用户ID',
  `phone`            varchar(32)  NOT NULL DEFAULT ''                 COMMENT '联系电话',
  `sort_no`          int          NOT NULL DEFAULT 0                  COMMENT '显示排序',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0启用 1停用',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dept_code` (`dept_code`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_leader_id` (`leader_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门表';

-- ------------------------------------------------------------------------------------
-- 2. 用户表：登录账号 + 组织归属
--    密码为 MD5Util.getMD5String 生成的 32 位小写十六进制串，字段预留 64 位便于后续换 BCrypt
-- ------------------------------------------------------------------------------------
CREATE TABLE `user` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `username`         varchar(32)  NOT NULL                            COMMENT '登录账号',
  `password`         varchar(64)  NOT NULL                            COMMENT '密码（32位MD5密文）',
  `real_name`        varchar(32)  NOT NULL DEFAULT ''                 COMMENT '真实姓名',
  `employee_no`      varchar(32)  DEFAULT NULL                        COMMENT '工号，可空；唯一约束允许多个NULL',
  `dept_id`          int unsigned NOT NULL DEFAULT 0                  COMMENT '所属部门ID',
  `position`         varchar(64)  NOT NULL DEFAULT ''                 COMMENT '岗位/职务',
  `job_level`        varchar(16)  NOT NULL DEFAULT ''                 COMMENT '职级（如 P5/M2），用于费用标准匹配',
  `phone`            varchar(20)  NOT NULL DEFAULT ''                 COMMENT '手机号（varchar，不用整型）',
  `email`            varchar(64)  NOT NULL DEFAULT ''                 COMMENT '邮箱',
  `gender`           tinyint      NOT NULL DEFAULT 0                  COMMENT '性别：0未知 1男 2女',
  `avatar`           varchar(255) NOT NULL DEFAULT ''                 COMMENT '头像地址',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0正常 1禁用',
  `last_login_time`  datetime     DEFAULT NULL                        COMMENT '最后登录时间',
  `remark`           varchar(255) NOT NULL DEFAULT ''                 COMMENT '备注',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_employee_no` (`employee_no`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ------------------------------------------------------------------------------------
-- 3. 角色表
--    data_scope 为数据权限范围：报销单列表查询时按此字段拼接 dept_id / user_id 条件
-- ------------------------------------------------------------------------------------
CREATE TABLE `role` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `role_code`        varchar(32)  NOT NULL                            COMMENT '角色编码，如 ADMIN/FINANCE/MANAGER/EMPLOYEE',
  `role_name`        varchar(32)  NOT NULL                            COMMENT '角色名称',
  `data_scope`       tinyint      NOT NULL DEFAULT 3                  COMMENT '数据权限：1全部 2本部门及以下 3仅本人',
  `description`      varchar(255) NOT NULL DEFAULT ''                 COMMENT '角色说明',
  `sort_no`          int          NOT NULL DEFAULT 0                  COMMENT '显示排序',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0启用 1停用',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

-- ------------------------------------------------------------------------------------
-- 4. 权限表：目录/菜单/按钮/接口四级，用 parent_id 组织为树
-- ------------------------------------------------------------------------------------
CREATE TABLE `permission` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `perm_code`        varchar(64)  NOT NULL                            COMMENT '权限标识，如 claim:audit',
  `perm_name`        varchar(64)  NOT NULL                            COMMENT '权限名称',
  `perm_type`        tinyint      NOT NULL DEFAULT 2                  COMMENT '类型：1目录 2菜单 3按钮 4接口',
  `parent_id`        int unsigned NOT NULL DEFAULT 0                  COMMENT '上级权限ID，0表示顶级',
  `path`             varchar(128) NOT NULL DEFAULT ''                 COMMENT '前端路由地址',
  `component`        varchar(128) NOT NULL DEFAULT ''                 COMMENT '前端组件路径',
  `icon`             varchar(64)  NOT NULL DEFAULT ''                 COMMENT '菜单图标',
  `sort_no`          int          NOT NULL DEFAULT 0                  COMMENT '显示排序',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0启用 1停用',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perm_code` (`perm_code`),
  KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限表';

-- ------------------------------------------------------------------------------------
-- 5. 用户-角色关联表（多对多：一人可兼任多角色，如部门经理同时具备审批与报销权限）
-- ------------------------------------------------------------------------------------
CREATE TABLE `user_role` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `user_id`          int unsigned NOT NULL                            COMMENT '用户ID',
  `role_id`          int unsigned NOT NULL                            COMMENT '角色ID',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`),
  KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

-- ------------------------------------------------------------------------------------
-- 6. 角色-权限关联表
-- ------------------------------------------------------------------------------------
CREATE TABLE `role_permission` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `role_id`          int unsigned NOT NULL                            COMMENT '角色ID',
  `perm_id`          int unsigned NOT NULL                            COMMENT '权限ID',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_perm` (`role_id`,`perm_id`),
  KEY `idx_perm_id` (`perm_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联表';

-- =====================================================================================
-- 二、项目（1 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 7. 项目表：报销单按项目归集成本，预算余量是规则引擎的资金约束输入
--    used_amount 在报销单审批通过/支付时累加，供规则 R006 预算校验读取
-- ------------------------------------------------------------------------------------
CREATE TABLE `project` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `project_code`     varchar(32)  NOT NULL                            COMMENT '项目编号',
  `project_name`     varchar(128) NOT NULL                            COMMENT '项目名称',
  `dept_id`          int unsigned NOT NULL DEFAULT 0                  COMMENT '归属部门ID',
  `manager_id`       int unsigned NOT NULL DEFAULT 0                  COMMENT '项目负责人用户ID',
  `budget_amount`    decimal(14,2) NOT NULL DEFAULT 0.00              COMMENT '预算总额',
  `used_amount`      decimal(14,2) NOT NULL DEFAULT 0.00              COMMENT '已使用金额（累计报销额）',
  `start_date`       date         DEFAULT NULL                        COMMENT '项目开始日期',
  `end_date`         date         DEFAULT NULL                        COMMENT '项目结束日期',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0进行中 1已结项 2已暂停',
  `remark`           varchar(255) NOT NULL DEFAULT ''                 COMMENT '备注',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_project_code` (`project_code`),
  KEY `idx_dept_id` (`dept_id`),
  KEY `idx_manager_id` (`manager_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='项目表';

-- =====================================================================================
-- 三、报销流程 —— 单头与明细（2 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 8. 报销单主表（报销申请单头）
--    流程状态机：
--      0草稿 --提交--> 1待机审 --规则拦截--> 2机审拦截
--                                 |--通过/警告--> 3待审批 --> 4审批中 --> 5审批通过 --> 7已支付
--                                                            |--驳回--> 6审批驳回
--      任何非支付态 -> 8已作废
--    audit_result / risk_level / hit_rule_count 为规则引擎结论的冗余落库，
--    避免列表页每次回查 rule_execute_log
-- ------------------------------------------------------------------------------------
CREATE TABLE `expense_claim` (
  `id`                  int unsigned NOT NULL AUTO_INCREMENT          COMMENT '主键',
  `claim_no`            varchar(32)  NOT NULL                         COMMENT '报销单号，如 BX202612130001',
  `applicant_id`        int unsigned NOT NULL                         COMMENT '报销人用户ID',
  `applicant_name`      varchar(32)  NOT NULL DEFAULT ''              COMMENT '报销人姓名快照',
  `dept_id`             int unsigned NOT NULL DEFAULT 0               COMMENT '报销人部门ID快照',
  `project_id`          int unsigned NOT NULL DEFAULT 0               COMMENT '归属项目ID，0表示非项目费用',
  `claim_type`          tinyint      NOT NULL DEFAULT 1               COMMENT '报销类型：1差旅费 2办公费 3业务招待费 4交通费 5其他',
  `title`               varchar(128) NOT NULL DEFAULT ''              COMMENT '报销事由标题',
  `reason`              varchar(500) NOT NULL DEFAULT ''              COMMENT '详细事由说明',
  `total_amount`        decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '报销总金额（明细汇总）',
  `invoice_amount`      decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '发票合计金额（识别结果汇总）',
  `invoice_count`       int          NOT NULL DEFAULT 0               COMMENT '发票张数',
  `status`              tinyint      NOT NULL DEFAULT 0               COMMENT '状态：0草稿 1待机审 2机审拦截 3待审批 4审批中 5审批通过 6审批驳回 7已支付 8已作废',
  `audit_result`        tinyint      NOT NULL DEFAULT 0               COMMENT '机审结论：0未执行 1通过 2通过但有警告 3拦截',
  `risk_level`          tinyint      NOT NULL DEFAULT 1               COMMENT '风险等级：1低 2中 3高',
  `risk_score`          int          NOT NULL DEFAULT 0               COMMENT '风险评分（命中规则分值累加）',
  `hit_rule_count`      int          NOT NULL DEFAULT 0               COMMENT '命中规则条数',
  `audit_summary`       varchar(500) NOT NULL DEFAULT ''              COMMENT '机审结论摘要',
  `current_node_no`     int          NOT NULL DEFAULT 0               COMMENT '当前审批节点序号，0表示未进入审批',
  `current_approver_id` int unsigned NOT NULL DEFAULT 0               COMMENT '当前待审批人用户ID',
  `submit_time`         datetime     DEFAULT NULL                     COMMENT '提交时间',
  `audit_time`          datetime     DEFAULT NULL                     COMMENT '机审完成时间',
  `finish_time`         datetime     DEFAULT NULL                     COMMENT '审批结束时间',
  `pay_time`            datetime     DEFAULT NULL                     COMMENT '付款时间',
  `pay_amount`          decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '实际付款金额',
  `remark`              varchar(255) NOT NULL DEFAULT ''              COMMENT '备注',
  `data_delete_flag`    tinyint      NOT NULL DEFAULT 0               COMMENT '删除标记：0正常 1已删除',
  `create_time`         datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`         datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_claim_no` (`claim_no`),
  KEY `idx_applicant_status` (`applicant_id`,`status`),
  KEY `idx_dept_status` (`dept_id`,`status`),
  KEY `idx_project_id` (`project_id`),
  KEY `idx_approver_status` (`current_approver_id`,`status`),
  KEY `idx_status_submit_time` (`status`,`submit_time`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报销单主表';

-- ------------------------------------------------------------------------------------
-- 9. 报销明细表（报销记录详细，内含发票识别结果快照字段）
--    设计说明：
--      a) 一行 = 一笔费用 + 一张发票（或无票费用），报销单维度汇总到主表 total_amount；
--      b) invoice_* 系列字段是对 invoice 识别结果的"时点快照"：发票被重新识别、
--         被其他单据引用或发票池数据被修正时，历史报销记录仍保持提交时原貌，
--         这是财务留痕的硬性要求，此处属有意反范式；
--      c) 保留 invoice_id 指向发票池，用于"重复报销"校验与溯源。
-- ------------------------------------------------------------------------------------
CREATE TABLE `expense_item` (
  `id`                  int unsigned NOT NULL AUTO_INCREMENT          COMMENT '主键',
  `claim_id`            int unsigned NOT NULL                         COMMENT '所属报销单ID',
  `item_no`             int          NOT NULL DEFAULT 1               COMMENT '单据内行号',
  `expense_type`        tinyint      NOT NULL DEFAULT 1               COMMENT '费用类型：1住宿 2城市间交通 3市内交通 4餐饮 5办公用品 6业务招待 7通讯 8其他',
  `occur_date`          date         DEFAULT NULL                     COMMENT '费用发生日期',
  `amount`              decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '本行报销金额',
  `tax_amount`          decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '本行税额',
  `description`         varchar(255) NOT NULL DEFAULT ''              COMMENT '费用说明',
  `city`                varchar(64)  NOT NULL DEFAULT ''              COMMENT '发生城市（差旅场景用于匹配城市级别标准）',
  `invoice_id`          int unsigned NOT NULL DEFAULT 0               COMMENT '关联发票池ID，0表示无票费用',
  -- ---- 以下为发票识别结果快照 ----
  `invoice_no`          varchar(32)  NOT NULL DEFAULT ''              COMMENT '【快照】发票号码',
  `invoice_code`        varchar(32)  NOT NULL DEFAULT ''              COMMENT '【快照】发票代码',
  `invoice_type`        tinyint      NOT NULL DEFAULT 0               COMMENT '【快照】发票类型：1增值税专票 2增值税普票 3电子发票 4火车票 5出租车票 6航空行程单 7其他',
  `invoice_date`        date         DEFAULT NULL                     COMMENT '【快照】开票日期',
  `seller_name`         varchar(128) NOT NULL DEFAULT ''              COMMENT '【快照】销售方名称',
  `seller_tax_no`       varchar(32)  NOT NULL DEFAULT ''              COMMENT '【快照】销售方纳税人识别号',
  `buyer_name`          varchar(128) NOT NULL DEFAULT ''              COMMENT '【快照】购买方名称',
  `invoice_amount`      decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '【快照】发票价税合计',
  `invoice_tax_amount`  decimal(14,2) NOT NULL DEFAULT 0.00           COMMENT '【快照】发票税额',
  `check_code`          varchar(32)  NOT NULL DEFAULT ''              COMMENT '【快照】校验码',
  `ocr_status`          tinyint      NOT NULL DEFAULT 0               COMMENT '【快照】识别状态：0未识别 1识别中 2识别成功 3识别失败',
  `ocr_confidence`      decimal(5,2) NOT NULL DEFAULT 0.00            COMMENT '【快照】识别置信度 0-100',
  `verify_status`       tinyint      NOT NULL DEFAULT 0               COMMENT '【快照】核验状态：0未核验 1核验通过 2核验失败（识别成功即视为核验通过）',
  `data_delete_flag`    tinyint      NOT NULL DEFAULT 0               COMMENT '删除标记：0正常 1已删除',
  `create_time`         datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`         datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_claim_id_item_no` (`claim_id`,`item_no`),
  KEY `idx_invoice_id` (`invoice_id`),
  KEY `idx_invoice_no` (`invoice_no`),
  KEY `idx_expense_type` (`expense_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报销明细表（含发票识别结果快照）';

-- =====================================================================================
-- 四、费用标准（规则引擎阈值数据源，1 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 10. 费用标准表：住宿/餐饮/交通等限额。规则 R005 按 (报销类型, 费用类型, 职级, 城市级别)
--     四元组命中唯一标准，超标即触发拦截
-- ------------------------------------------------------------------------------------
CREATE TABLE `expense_standard` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT              COMMENT '主键',
  `standard_code`    varchar(32)  NOT NULL                             COMMENT '标准编码',
  `standard_name`    varchar(64)  NOT NULL DEFAULT ''                  COMMENT '标准名称',
  `claim_type`       tinyint      NOT NULL DEFAULT 0                   COMMENT '适用报销类型：0全部，其余同 expense_claim.claim_type',
  `expense_type`     tinyint      NOT NULL DEFAULT 0                   COMMENT '适用费用类型：0全部，其余同 expense_item.expense_type',
  `job_level`        varchar(16)  NOT NULL DEFAULT '0'                 COMMENT '适用职级，0表示不限',
  `city_level`       tinyint      NOT NULL DEFAULT 0                   COMMENT '城市级别：0不限 1一线 2二线 3其他',
  `limit_amount`     decimal(12,2) NOT NULL DEFAULT 0.00               COMMENT '限额值',
  `limit_unit`       tinyint      NOT NULL DEFAULT 1                   COMMENT '限额单位：1元/天 2元/次 3元/人/天 4按实报销(不限额)',
  `exceed_ratio`     decimal(5,2) NOT NULL DEFAULT 0.00                COMMENT '允许上浮比例(%)，10表示可超标准10%',
  `effective_date`   date         NOT NULL DEFAULT '2026-01-01'        COMMENT '生效日期',
  `expire_date`      date         DEFAULT NULL                         COMMENT '失效日期，NULL表示长期有效',
  `status`           tinyint      NOT NULL DEFAULT 0                   COMMENT '状态：0启用 1停用',
  `remark`           varchar(255) NOT NULL DEFAULT ''                  COMMENT '备注',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                   COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP   COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_standard_code` (`standard_code`),
  KEY `idx_match` (`claim_type`,`expense_type`,`city_level`,`job_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='费用标准表';

-- =====================================================================================
-- 五、发票与识别信息（3 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 11. 发票表（发票池 / 识别结果结构化主体）
--     核验说明：系统不具备税局验真接口，业务上以"OCR 识别成功"作为"发票核验通过"，
--     故 ocr_status=2 时同事务将 verify_status 置 1；字段独立保留以便后续接入验真接口。
--     发票池独立于报销单：一张发票可先入库，之后被某张报销单引用（use_flag 控制）。
-- ------------------------------------------------------------------------------------
CREATE TABLE `invoice` (
  `id`                 int unsigned NOT NULL AUTO_INCREMENT            COMMENT '主键',
  `invoice_no`         varchar(32)  DEFAULT NULL                       COMMENT '发票号码（唯一，用于重复报销校验；未识别成功时为NULL）',
  `invoice_code`       varchar(32)  NOT NULL DEFAULT ''                COMMENT '发票代码',
  `invoice_type`       tinyint      NOT NULL DEFAULT 0                 COMMENT '发票类型：1增值税专票 2增值税普票 3电子发票 4火车票 5出租车票 6航空行程单 7其他',
  `invoice_date`       date         DEFAULT NULL                       COMMENT '开票日期',
  `buyer_name`         varchar(128) NOT NULL DEFAULT ''                COMMENT '购买方名称',
  `buyer_tax_no`       varchar(32)  NOT NULL DEFAULT ''                COMMENT '购买方纳税人识别号',
  `seller_name`        varchar(128) NOT NULL DEFAULT ''                COMMENT '销售方名称',
  `seller_tax_no`      varchar(32)  NOT NULL DEFAULT ''                COMMENT '销售方纳税人识别号',
  `total_amount`       decimal(14,2) NOT NULL DEFAULT 0.00             COMMENT '价税合计金额',
  `tax_amount`         decimal(14,2) NOT NULL DEFAULT 0.00             COMMENT '税额合计',
  `without_tax_amount` decimal(14,2) NOT NULL DEFAULT 0.00             COMMENT '不含税金额',
  `check_code`         varchar(32)  NOT NULL DEFAULT ''                COMMENT '校验码',
  `machine_no`         varchar(32)  NOT NULL DEFAULT ''                COMMENT '开票机号/机器编号',
  `file_path`          varchar(255) NOT NULL DEFAULT ''                COMMENT '原件存储路径（图片/PDF/OFD）',
  `file_type`          tinyint      NOT NULL DEFAULT 1                 COMMENT '文件类型：1图片 2PDF 3OFD',
  `file_md5`           varchar(32)  NOT NULL DEFAULT ''                COMMENT '文件MD5，用于同一张发票重复上传拦截',
  `ocr_status`         tinyint      NOT NULL DEFAULT 0                 COMMENT '识别状态：0待识别 1识别中 2识别成功 3识别失败',
  `ocr_confidence`     decimal(5,2) NOT NULL DEFAULT 0.00              COMMENT '整体识别置信度 0-100',
  `ocr_time`           datetime     DEFAULT NULL                       COMMENT '识别完成时间',
  `verify_status`      tinyint      NOT NULL DEFAULT 0                 COMMENT '核验状态：0未核验 1核验通过 2核验失败（识别成功即核验通过）',
  `verify_time`        datetime     DEFAULT NULL                       COMMENT '核验时间',
  `verify_remark`      varchar(255) NOT NULL DEFAULT ''                COMMENT '核验说明',
  `claim_id`           int unsigned NOT NULL DEFAULT 0                 COMMENT '当前关联报销单ID，0表示未报销',
  `uploader_id`        int unsigned NOT NULL DEFAULT 0                 COMMENT '上传人用户ID',
  `use_flag`           tinyint      NOT NULL DEFAULT 0                 COMMENT '使用状态：0未使用 1已使用 2已作废',
  `duplicate_flag`     tinyint      NOT NULL DEFAULT 0                 COMMENT '疑似重复标记：0正常 1疑似重复',
  `remark`             varchar(255) NOT NULL DEFAULT ''                COMMENT '备注',
  `data_delete_flag`   tinyint      NOT NULL DEFAULT 0                 COMMENT '删除标记：0正常 1已删除',
  `create_time`        datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`        datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_invoice_no` (`invoice_no`),
  KEY `idx_invoice_code_date` (`invoice_code`,`invoice_date`),
  KEY `idx_seller_name` (`seller_name`),
  KEY `idx_claim_id` (`claim_id`),
  KEY `idx_uploader_id` (`uploader_id`),
  KEY `idx_file_md5` (`file_md5`),
  KEY `idx_ocr_status` (`ocr_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发票表（识别信息主表）';

-- ------------------------------------------------------------------------------------
-- 12. 发票明细行表（增值税发票货物/服务清单，OCR 明细区识别结果）
-- ------------------------------------------------------------------------------------
CREATE TABLE `invoice_item` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `invoice_id`       int unsigned NOT NULL                            COMMENT '所属发票ID',
  `item_no`          int          NOT NULL DEFAULT 1                  COMMENT '行号',
  `goods_name`       varchar(255) NOT NULL DEFAULT ''                 COMMENT '货物或应税劳务名称',
  `spec`             varchar(64)  NOT NULL DEFAULT ''                 COMMENT '规格型号',
  `unit`             varchar(16)  NOT NULL DEFAULT ''                 COMMENT '单位',
  `quantity`         decimal(14,3) NOT NULL DEFAULT 0.000             COMMENT '数量',
  `unit_price`       decimal(14,4) NOT NULL DEFAULT 0.0000            COMMENT '单价',
  `amount`           decimal(14,2) NOT NULL DEFAULT 0.00              COMMENT '金额（不含税）',
  `tax_rate`         decimal(5,2) NOT NULL DEFAULT 0.00               COMMENT '税率(%)',
  `tax_amount`       decimal(14,2) NOT NULL DEFAULT 0.00              COMMENT '税额',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_invoice_id_item_no` (`invoice_id`,`item_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='发票明细行表';

-- ------------------------------------------------------------------------------------
-- 13. OCR 识别记录表（每次识别请求一条，保留原始报文，便于复现与算法调优）
--     raw_result 存引擎原始报文；结构化结果落在 invoice / invoice_item
-- ------------------------------------------------------------------------------------
CREATE TABLE `ocr_record` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `invoice_id`       int unsigned NOT NULL DEFAULT 0                  COMMENT '关联发票ID',
  `request_id`       varchar(64)  NOT NULL DEFAULT ''                 COMMENT '识别请求流水号（第三方返回）',
  `engine`           varchar(64)  NOT NULL DEFAULT ''                 COMMENT '识别引擎：BAIDU/TENCENT/ALIYUN 等',
  `ocr_type`         tinyint      NOT NULL DEFAULT 1                  COMMENT '识别方式：1图片识别 2PDF识别 3OFD识别',
  `file_path`        varchar(255) NOT NULL DEFAULT ''                 COMMENT '本次识别的文件路径',
  `field_json`       text                                            COMMENT '结构化识别字段JSON（号码/金额/日期/购销方等）',
  `raw_result`       mediumtext                                      COMMENT '引擎原始返回报文',
  `confidence`       decimal(5,2) NOT NULL DEFAULT 0.00               COMMENT '整体置信度',
  `cost_ms`          int          NOT NULL DEFAULT 0                  COMMENT '识别耗时(毫秒)',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0待识别 1识别中 2识别成功 3识别失败（同 InvoiceDict.OcrStatus）',
  `error_msg`        varchar(255) NOT NULL DEFAULT ''                 COMMENT '失败原因',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_invoice_id` (`invoice_id`),
  KEY `idx_request_id` (`request_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='OCR识别记录表';

-- =====================================================================================
-- 六、规则引擎（3 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 14. 规则主表
--     expression 存可执行表达式（SpEL/QLExpress），condition_json 存前端可视化配置；
--     引擎优先解析 condition_json 执行，复杂规则回落到 expression。
--     action 决定命中处置：1通过 2警告(可继续人工审批) 3拦截(直接驳回)
-- ------------------------------------------------------------------------------------
CREATE TABLE `rule` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `rule_code`        varchar(32)  NOT NULL                            COMMENT '规则编码，如 R001',
  `rule_name`        varchar(64)  NOT NULL                            COMMENT '规则名称',
  `rule_category`    tinyint      NOT NULL DEFAULT 1                  COMMENT '规则分类：1发票合规 2费用标准 3重复报销 4预算控制 5时限合规 6其他',
  `claim_type`       tinyint      NOT NULL DEFAULT 0                  COMMENT '适用报销类型：0全部，其余同 expense_claim.claim_type',
  `expression`       text                                            COMMENT '可执行表达式（SpEL），复杂规则使用',
  `condition_json`   text                                            COMMENT '可视化条件JSON，如 {"logic":"AND","items":[...]}',
  `field_scope`      varchar(255) NOT NULL DEFAULT ''                 COMMENT '规则涉及字段清单，用于前端展示与动态表单',
  `threshold_amount` decimal(14,2) NOT NULL DEFAULT 0.00              COMMENT '阈值金额（金额类规则）',
  `threshold_value`  varchar(64)  NOT NULL DEFAULT ''                 COMMENT '阈值（天数/张数/置信度等非金额阈值）',
  `action`           tinyint      NOT NULL DEFAULT 1                  COMMENT '命中动作：1通过 2警告 3拦截',
  `risk_score`       int          NOT NULL DEFAULT 0                  COMMENT '命中后风险分值',
  `priority`         int          NOT NULL DEFAULT 100                 COMMENT '执行优先级，值小者优先',
  `version`          int          NOT NULL DEFAULT 1                  COMMENT '规则版本号，修改后自增便于追溯',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0启用 1停用',
  `description`      varchar(500) NOT NULL DEFAULT ''                 COMMENT '规则说明/业务依据',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rule_code` (`rule_code`),
  KEY `idx_status_priority` (`status`,`priority`),
  KEY `idx_category` (`rule_category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核规则表';

-- ------------------------------------------------------------------------------------
-- 15. 规则条件明细表：一条规则可含多个条件，同 group_no 为同组（组内按 logic_type 组合），
--     组按 sort_no 顺序求值，满足"条件组可视化配置"
-- ------------------------------------------------------------------------------------
CREATE TABLE `rule_condition` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `rule_id`          int unsigned NOT NULL                            COMMENT '所属规则ID',
  `group_no`         int          NOT NULL DEFAULT 1                  COMMENT '条件组序号',
  `field_name`       varchar(64)  NOT NULL                            COMMENT '字段名，如 claim.total_amount / invoice.invoice_date / invoice.ocr_confidence',
  `field_label`      varchar(64)  NOT NULL DEFAULT ''                 COMMENT '字段中文名，仅用于展示',
  `operator`         varchar(16)  NOT NULL DEFAULT 'eq'               COMMENT '运算符：eq ne gt ge lt le between in not_in contains not_null',
  `field_value`      varchar(255) NOT NULL DEFAULT ''                 COMMENT '比较值；between/in 用逗号分隔',
  `value_type`       tinyint      NOT NULL DEFAULT 1                  COMMENT '值类型：1数字 2文本 3日期 4枚举',
  `logic_type`       tinyint      NOT NULL DEFAULT 1                  COMMENT '组内逻辑：1且 2或',
  `sort_no`          int          NOT NULL DEFAULT 0                  COMMENT '组内排序',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_rule_id_group` (`rule_id`,`group_no`,`sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='规则条件明细表';

-- ------------------------------------------------------------------------------------
-- 16. 规则执行日志表：一次机审对每条规则写一行（命中与否均记录），
--     支撑"为什么被拦截"的可解释性展示与规则命中率统计
-- ------------------------------------------------------------------------------------
CREATE TABLE `rule_execute_log` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `batch_no`         varchar(32)  NOT NULL DEFAULT ''                 COMMENT '本次机审批次号',
  `claim_id`         int unsigned NOT NULL                            COMMENT '报销单ID',
  `rule_id`          int unsigned NOT NULL DEFAULT 0                  COMMENT '规则ID',
  `rule_code`        varchar(32)  NOT NULL DEFAULT ''                 COMMENT '规则编码快照',
  `rule_name`        varchar(64)  NOT NULL DEFAULT ''                 COMMENT '规则名称快照',
  `rule_version`     int          NOT NULL DEFAULT 1                  COMMENT '规则版本快照',
  `hit_flag`         tinyint      NOT NULL DEFAULT 0                  COMMENT '是否命中：0未命中 1命中',
  `action`           tinyint      NOT NULL DEFAULT 1                  COMMENT '命中动作：1通过 2警告 3拦截',
  `risk_score`       int          NOT NULL DEFAULT 0                  COMMENT '本条命中计分',
  `target_type`      tinyint      NOT NULL DEFAULT 1                  COMMENT '校验对象：1报销单 2明细行 3发票',
  `target_id`        int unsigned NOT NULL DEFAULT 0                  COMMENT '校验对象ID（明细行ID或发票ID）',
  `actual_value`     varchar(255) NOT NULL DEFAULT ''                 COMMENT '实际值，如"实际住宿 780"',
  `expect_value`     varchar(255) NOT NULL DEFAULT ''                 COMMENT '期望值，如"标准限额 600"',
  `message`          varchar(500) NOT NULL DEFAULT ''                 COMMENT '提示信息，直接展示给报销人与审批人',
  `cost_ms`          int          NOT NULL DEFAULT 0                  COMMENT '单条规则执行耗时(毫秒)',
  `execute_time`     datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '执行时间',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_claim_id` (`claim_id`),
  KEY `idx_rule_id` (`rule_id`),
  KEY `idx_batch_no` (`batch_no`),
  KEY `idx_hit_time` (`hit_flag`,`execute_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='规则执行日志表';

-- =====================================================================================
-- 七、审批流程（2 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 17. 流程节点配置表：按 flow_code 定义审批链，condition_expr 支持金额分级审批
--     （如 total_amount>10000 才走总经理节点），approver_type 决定审批人解析方式
-- ------------------------------------------------------------------------------------
CREATE TABLE `flow_node` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `flow_code`        varchar(32)  NOT NULL DEFAULT 'DEFAULT'          COMMENT '流程编码，DEFAULT为默认流程',
  `flow_name`        varchar(64)  NOT NULL DEFAULT '默认报销审批流程'  COMMENT '流程名称',
  `node_no`          int          NOT NULL DEFAULT 1                  COMMENT '节点序号，从1开始',
  `node_name`        varchar(64)  NOT NULL DEFAULT ''                 COMMENT '节点名称',
  `approver_type`    tinyint      NOT NULL DEFAULT 1                  COMMENT '审批人类型：1指定用户 2指定角色 3部门负责人 4上级部门负责人 5财务负责人',
  `approver_value`   varchar(128) NOT NULL DEFAULT ''                 COMMENT '审批人取值：用户ID或角色编码，按类型解释',
  `condition_expr`   varchar(255) NOT NULL DEFAULT ''                 COMMENT '节点生效条件，空表示必走，如 total_amount>10000',
  `allow_reject`     tinyint      NOT NULL DEFAULT 1                  COMMENT '是否允许驳回：0否 1是',
  `timeout_hours`    int          NOT NULL DEFAULT 48                 COMMENT '超时提醒时长(小时)',
  `status`           tinyint      NOT NULL DEFAULT 0                  COMMENT '状态：0启用 1停用',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_flow_node` (`flow_code`,`node_no`),
  KEY `idx_flow_code` (`flow_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批流程节点配置表';

-- ------------------------------------------------------------------------------------
-- 18. 审批记录表（同时承担待办任务）：action=0 表示该节点待处理；
--     每次审批动作写一行，驳回后重新提交会新增 round_no 自增的同序号记录，保留完整轨迹
-- ------------------------------------------------------------------------------------
CREATE TABLE `approval_record` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `claim_id`         int unsigned NOT NULL                            COMMENT '报销单ID',
  `flow_code`        varchar(32)  NOT NULL DEFAULT 'DEFAULT'          COMMENT '流程编码快照',
  `node_no`          int          NOT NULL DEFAULT 1                  COMMENT '节点序号',
  `node_name`        varchar(64)  NOT NULL DEFAULT ''                 COMMENT '节点名称快照',
  `round_no`         int          NOT NULL DEFAULT 1                  COMMENT '审批轮次，驳回重提后自增',
  `approver_id`      int unsigned NOT NULL DEFAULT 0                  COMMENT '审批人用户ID',
  `approver_name`    varchar(32)  NOT NULL DEFAULT ''                 COMMENT '审批人姓名快照',
  `approver_role`    varchar(32)  NOT NULL DEFAULT ''                 COMMENT '审批人角色编码快照',
  `action`           tinyint      NOT NULL DEFAULT 0                  COMMENT '处理结果：0待处理 1同意 2驳回 3转办 4加签',
  `opinion`          varchar(500) NOT NULL DEFAULT ''                 COMMENT '审批意见',
  `arrive_time`      datetime     DEFAULT NULL                        COMMENT '任务到达时间',
  `handle_time`      datetime     DEFAULT NULL                        COMMENT '处理时间',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_claim_id_node` (`claim_id`,`round_no`,`node_no`),
  KEY `idx_approver_action` (`approver_id`,`action`),
  KEY `idx_action_arrive` (`action`,`arrive_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批记录表';

-- =====================================================================================
-- 八、操作日志（1 表）
-- =====================================================================================

-- ------------------------------------------------------------------------------------
-- 19. 操作日志表：记录规则维护、单据审批、权限变更等敏感操作，满足合规审计
-- ------------------------------------------------------------------------------------
CREATE TABLE `operation_log` (
  `id`               int unsigned NOT NULL AUTO_INCREMENT             COMMENT '主键',
  `user_id`          int unsigned NOT NULL DEFAULT 0                  COMMENT '操作人用户ID',
  `username`         varchar(32)  NOT NULL DEFAULT ''                 COMMENT '操作人账号快照',
  `module`           varchar(64)  NOT NULL DEFAULT ''                 COMMENT '业务模块，如 报销单/规则引擎',
  `operation`        varchar(128) NOT NULL DEFAULT ''                 COMMENT '操作描述',
  `method`           varchar(255) NOT NULL DEFAULT ''                 COMMENT '请求方法签名',
  `request_uri`      varchar(255) NOT NULL DEFAULT ''                 COMMENT '请求地址',
  `params`           text                                            COMMENT '请求参数（敏感字段脱敏）',
  `result_code`      int          NOT NULL DEFAULT 0                  COMMENT '返回业务码：0成功 1失败',
  `error_msg`        varchar(500) NOT NULL DEFAULT ''                 COMMENT '异常信息',
  `ip`               varchar(64)  NOT NULL DEFAULT ''                 COMMENT '来源IP',
  `cost_ms`          int          NOT NULL DEFAULT 0                  COMMENT '耗时(毫秒)',
  `operate_time`     datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '操作时间',
  `data_delete_flag` tinyint      NOT NULL DEFAULT 0                  COMMENT '删除标记：0正常 1已删除',
  `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
  `update_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_time` (`user_id`,`operate_time`),
  KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- =====================================================================================
-- 九、初始化数据（可按需整段删除）
--     所有账号初始密码均为 123456
--     MD5("123456") = e10adc3949ba59abbe56e057f20f883e
-- =====================================================================================

-- 9.1 部门
INSERT INTO `department` (`id`,`dept_code`,`dept_name`,`parent_id`,`ancestors`,`leader_id`,`sort_no`) VALUES
(1,'D001','总公司',0,'0',1,1),
(2,'D002','财务部',1,'0,1',4,2),
(3,'D003','技术研发部',1,'0,1',3,3),
(4,'D004','市场部',1,'0,1',5,4);

-- 9.2 用户
INSERT INTO `user` (`id`,`username`,`password`,`real_name`,`employee_no`,`dept_id`,`position`,`job_level`,`phone`,`email`) VALUES
(1,'admin','e10adc3949ba59abbe56e057f20f883e','系统管理员','A0001',1,'系统管理员','M3','13800000001','admin@expense.com'),
(2,'zhangsan','e10adc3949ba59abbe56e057f20f883e','张三','A0002',3,'高级工程师','P5','13800000002','zhangsan@expense.com'),
(3,'lisi','e10adc3949ba59abbe56e057f20f883e','李四','A0003',3,'技术研发部经理','M2','13800000003','lisi@expense.com'),
(4,'wangwu','e10adc3949ba59abbe56e057f20f883e','王五','A0004',2,'财务审核专员','P6','13800000004','wangwu@expense.com'),
(5,'zhaoliu','e10adc3949ba59abbe56e057f20f883e','赵六','A0005',4,'市场部经理','M2','13800000005','zhaoliu@expense.com');

-- 9.3 角色
INSERT INTO `role` (`id`,`role_code`,`role_name`,`data_scope`,`description`) VALUES
(1,'ADMIN','系统管理员',1,'全部数据权限，负责用户、角色、规则维护'),
(2,'FINANCE','财务审核员',1,'全公司单据复核与付款，可查看全部报销单'),
(3,'MANAGER','部门经理',2,'本部门数据权限，负责本部门报销审批'),
(4,'EMPLOYEE','普通员工',3,'仅本人数据权限，发起报销申请');

-- 9.4 权限
INSERT INTO `permission` (`id`,`perm_code`,`perm_name`,`perm_type`,`parent_id`,`path`,`sort_no`) VALUES
(1,'claim:list','报销单查询',2,0,'/claim/list',1),
(2,'claim:view','报销单详情',2,0,'/claim/detail',2),
(3,'claim:add','报销单新增',3,0,'',3),
(4,'claim:edit','报销单修改',3,0,'',4),
(5,'claim:delete','报销单删除',3,0,'',5),
(6,'claim:audit','机审结果复核',3,0,'',6),
(7,'claim:approve','报销审批',3,0,'',7),
(8,'invoice:upload','发票上传识别',3,0,'',8),
(9,'invoice:view','发票查验',2,0,'/invoice/list',9),
(10,'rule:view','规则列表',2,0,'/rule/list',10),
(11,'rule:edit','规则维护',3,0,'',11),
(12,'project:view','项目管理',2,0,'/project/list',12),
(13,'project:edit','项目维护',3,0,'',13),
(14,'user:view','用户管理',2,0,'/user/list',14),
(15,'user:edit','用户维护',3,0,'',15),
(16,'report:view','统计报表',2,0,'/report/index',16);

-- 9.5 用户角色
INSERT INTO `user_role` (`user_id`,`role_id`) VALUES
(1,1),(2,4),(3,3),(4,2),(5,3);

-- 9.6 角色权限
INSERT INTO `role_permission` (`role_id`,`perm_id`) VALUES
-- ADMIN：全部权限
(1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9),(1,10),(1,11),(1,12),(1,13),(1,14),(1,15),(1,16),
-- FINANCE：查看全部单据、机审复核、发票查验、规则查看、报表
(2,1),(2,2),(2,6),(2,9),(2,10),(2,16),
-- MANAGER：查看本部门单据、审批、报表
(3,1),(3,2),(3,7),(3,16),
-- EMPLOYEE：单据查询/新增/修改/删除、发票上传
(4,1),(4,2),(4,3),(4,4),(4,5),(4,8),(4,9);

-- 9.7 项目
INSERT INTO `project` (`id`,`project_code`,`project_name`,`dept_id`,`manager_id`,`budget_amount`,`used_amount`,`start_date`,`end_date`,`status`) VALUES
(1,'PRJ2026001','智能办公平台建设项目',3,3,500000.00,120000.00,'2026-01-01','2026-12-31',0),
(2,'PRJ2026002','华东市场推广项目',4,5,200000.00,15000.00,'2026-03-01','2026-11-30',0);

-- 9.8 费用标准
INSERT INTO `expense_standard` (`standard_code`,`standard_name`,`claim_type`,`expense_type`,`job_level`,`city_level`,`limit_amount`,`limit_unit`,`exceed_ratio`,`effective_date`,`remark`) VALUES
('STD-HOTEL-01','住宿费标准-一线城市',1,1,'0',1,600.00,1,10.00,'2026-01-01','北上广深'),
('STD-HOTEL-02','住宿费标准-二线城市',1,1,'0',2,450.00,1,10.00,'2026-01-01','省会城市'),
('STD-HOTEL-03','住宿费标准-其他城市',1,1,'0',3,350.00,1,10.00,'2026-01-01','其他地市'),
('STD-MEAL-01','餐饮补助标准',1,4,'0',0,100.00,1,0.00,'2026-01-01','按出差天数计'),
('STD-TRAFFIC-01','城市间交通费',1,2,'0',0,0.00,4,0.00,'2026-01-01','按实报销，需附票据'),
('STD-LOCAL-01','市内交通费',1,3,'0',0,80.00,1,0.00,'2026-01-01','按天限额');

-- 9.9 审核规则（规则引擎核心配置）
INSERT INTO `rule` (`id`,`rule_code`,`rule_name`,`rule_category`,`claim_type`,`expression`,`threshold_amount`,`threshold_value`,`action`,`risk_score`,`priority`,`description`) VALUES
(1,'R001','发票重复报销校验',3,0,'#invoiceDuplicate == true',0.00,'',3,50,10,'发票号码在已报销记录中存在，判定为重复报销'),
(2,'R002','发票与明细金额一致性校验',1,0,'#abs(#claim.invoiceAmount - #claim.totalAmount) > 0.01',0.01,'',3,40,20,'发票合计金额与报销明细合计金额差额超过0.01元'),
(3,'R003','发票识别置信度校验',1,0,'#invoice.ocrConfidence < 80',0.00,'80',2,20,30,'OCR整体置信度低于80，提示人工核对原件'),
(4,'R004','发票开具时限校验',5,0,'#dateDiff(#invoice.invoiceDate, #now) > 90',0.00,'90',2,15,40,'发票开具日期距提交日期超过90天'),
(5,'R005','住宿费标准校验',2,1,'#item.amount > #standard.limitAmount * (1 + #standard.exceedRatio / 100)',0.00,'',3,30,50,'住宿费超出职级/城市级别对应的费用标准'),
(6,'R006','项目预算余量校验',4,0,'#claim.totalAmount > (#project.budgetAmount - #project.usedAmount)',0.00,'',3,40,60,'报销金额超过项目剩余预算'),
(7,'R007','大额报销强制复核',6,0,'#claim.totalAmount > 5000',5000.00,'',2,25,70,'单笔报销超过5000元，转财务人工复核'),
(8,'R008','连号发票检测',1,0,'#serialInvoiceCount >= 3',0.00,'3',2,30,80,'同一销售方同日连号发票达3张及以上，存在拆单嫌疑');

-- 9.10 规则条件（可视化配置示例）
INSERT INTO `rule_condition` (`rule_id`,`group_no`,`field_name`,`field_label`,`operator`,`field_value`,`value_type`,`logic_type`,`sort_no`) VALUES
(1,1,'invoice.invoice_no','发票号码','in','claim_history.invoice_no',2,1,1),
(3,1,'invoice.ocr_confidence','识别置信度','lt','80',1,1,1),
(4,1,'invoice.invoice_date','开票日期','gt','now - 90d',3,1,1),
(5,1,'item.expense_type','费用类型','eq','1',4,1,1),
(5,1,'item.amount','报销金额','gt','standard.limit_amount',1,1,2),
(6,1,'project.budget_amount','预算总额','not_null','',1,1,1),
(6,1,'claim.total_amount','报销金额','gt','project.budget_amount - project.used_amount',1,1,2),
(7,1,'claim.total_amount','报销金额','gt','5000',1,1,1);

-- 9.11 审批流程节点（默认流程：部门经理 -> 财务审核 -> 大额加总经理）
INSERT INTO `flow_node` (`flow_code`,`flow_name`,`node_no`,`node_name`,`approver_type`,`approver_value`,`condition_expr`,`timeout_hours`) VALUES
('DEFAULT','默认报销审批流程',1,'部门经理审批',3,'','',48),
('DEFAULT','默认报销审批流程',2,'财务审核',2,'FINANCE','',24),
('DEFAULT','默认报销审批流程',3,'总经理审批',1,'1','total_amount>10000',48);

-- =====================================================================================
-- 十、常用查询验证（可选执行）
-- =====================================================================================
-- 待我审批的报销单
-- SELECT c.claim_no, c.title, c.total_amount, c.status
-- FROM expense_claim c
-- WHERE c.current_approver_id = 3 AND c.status IN (3,4) AND c.data_delete_flag = 0;

-- 某单据的机审命中明细（可解释性展示）
-- SELECT r.rule_code, r.rule_name, l.message, l.actual_value, l.expect_value
-- FROM rule_execute_log l JOIN rule r ON r.id = l.rule_id
-- WHERE l.claim_id = 1 AND l.hit_flag = 1 ORDER BY r.priority;

-- 重复发票排查（同号跨单）
-- SELECT invoice_no, COUNT(*) FROM invoice
-- WHERE invoice_no IS NOT NULL GROUP BY invoice_no HAVING COUNT(*) > 1;
