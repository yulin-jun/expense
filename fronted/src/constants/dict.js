/**
 * 字典兜底常量 —— 由 scripts/gen-dict.mjs 自动生成，请勿手工修改。
 *
 * 数据来源：后端 com.backend.dict 下 7 个模块类中的枚举。
 * 运行时以 GET /dict/all 的返回值为唯一事实来源；本文件仅在接口不可用时
 * 用于渲染下拉与标签，避免页面白屏。后端枚举变更后执行：npm run gen:dict
 *
 * 合计 30 个字典 / 121 项。
 */

export const EnableStatus = [
  { code: 0, label: '启用' },
  { code: 1, label: '停用' },
]

export const DeleteFlag = [
  { code: 0, label: '正常' },
  { code: 1, label: '已删除' },
]

export const YesNo = [
  { code: 0, label: '否' },
  { code: 1, label: '是' },
]

export const ExecuteResult = [
  { code: 0, label: '成功' },
  { code: 1, label: '失败' },
]

export const PermType = [
  { code: 1, label: '目录' },
  { code: 2, label: '菜单' },
  { code: 3, label: '按钮' },
  { code: 4, label: '接口' },
]

export const DataScope = [
  { code: 1, label: '全部数据' },
  { code: 2, label: '本部门及以下' },
  { code: 3, label: '仅本人' },
]

export const Gender = [
  { code: 0, label: '未知' },
  { code: 1, label: '男' },
  { code: 2, label: '女' },
]

export const ProjectStatus = [
  { code: 0, label: '进行中' },
  { code: 1, label: '已结项' },
  { code: 2, label: '已暂停' },
]

export const ClaimType = [
  { code: 1, label: '差旅费' },
  { code: 2, label: '办公费' },
  { code: 3, label: '业务招待费' },
  { code: 4, label: '交通费' },
  { code: 5, label: '其他' },
]

export const ExpenseType = [
  { code: 1, label: '住宿' },
  { code: 2, label: '城市间交通' },
  { code: 3, label: '市内交通' },
  { code: 4, label: '餐饮' },
  { code: 5, label: '办公用品' },
  { code: 6, label: '业务招待' },
  { code: 7, label: '通讯' },
  { code: 8, label: '其他' },
]

export const ClaimStatus = [
  { code: 0, label: '草稿' },
  { code: 1, label: '待机审' },
  { code: 2, label: '机审拦截' },
  { code: 3, label: '待审批' },
  { code: 4, label: '审批中' },
  { code: 5, label: '审批通过' },
  { code: 6, label: '审批驳回' },
  { code: 7, label: '已支付' },
  { code: 8, label: '已作废' },
]

export const AuditResult = [
  { code: 0, label: '未执行' },
  { code: 1, label: '通过' },
  { code: 2, label: '通过但有警告' },
  { code: 3, label: '拦截' },
]

export const RiskLevel = [
  { code: 1, label: '低' },
  { code: 2, label: '中' },
  { code: 3, label: '高' },
]

export const CityLevel = [
  { code: 0, label: '不限' },
  { code: 1, label: '一线城市' },
  { code: 2, label: '二线城市' },
  { code: 3, label: '其他城市' },
]

export const LimitUnit = [
  { code: 1, label: '元/天' },
  { code: 2, label: '元/次' },
  { code: 3, label: '元/人/天' },
  { code: 4, label: '按实报销' },
]

export const InvoiceType = [
  { code: 1, label: '增值税专用发票' },
  { code: 2, label: '增值税普通发票' },
  { code: 3, label: '电子发票' },
  { code: 4, label: '火车票' },
  { code: 5, label: '出租车票' },
  { code: 6, label: '航空运输电子客票行程单' },
  { code: 7, label: '其他' },
]

export const OcrStatus = [
  { code: 0, label: '待识别' },
  { code: 1, label: '识别中' },
  { code: 2, label: '识别成功' },
  { code: 3, label: '识别失败' },
]

export const VerifyStatus = [
  { code: 0, label: '未核验' },
  { code: 1, label: '核验通过' },
  { code: 2, label: '核验失败' },
]

export const FileType = [
  { code: 1, label: '图片' },
  { code: 2, label: 'PDF' },
  { code: 3, label: 'OFD' },
]

export const UseFlag = [
  { code: 0, label: '未使用' },
  { code: 1, label: '已使用' },
  { code: 2, label: '已作废' },
]

export const DuplicateFlag = [
  { code: 0, label: '正常' },
  { code: 1, label: '疑似重复' },
]

export const RuleCategory = [
  { code: 1, label: '发票合规' },
  { code: 2, label: '费用标准' },
  { code: 3, label: '重复报销' },
  { code: 4, label: '预算控制' },
  { code: 5, label: '时限合规' },
  { code: 6, label: '其他' },
]

export const RuleAction = [
  { code: 1, label: '通过' },
  { code: 2, label: '警告' },
  { code: 3, label: '拦截' },
]

export const ValueType = [
  { code: 1, label: '数字' },
  { code: 2, label: '文本' },
  { code: 3, label: '日期' },
  { code: 4, label: '枚举' },
]

export const RuleOperator = [
  { code: 'eq', label: '等于' },
  { code: 'ne', label: '不等于' },
  { code: 'gt', label: '大于' },
  { code: 'ge', label: '大于等于' },
  { code: 'lt', label: '小于' },
  { code: 'le', label: '小于等于' },
  { code: 'between', label: '介于' },
  { code: 'in', label: '包含于' },
  { code: 'not_in', label: '不包含于' },
  { code: 'contains', label: '包含' },
  { code: 'not_null', label: '不为空' },
]

export const HitFlag = [
  { code: 0, label: '未命中' },
  { code: 1, label: '命中' },
]

export const TargetType = [
  { code: 1, label: '报销单' },
  { code: 2, label: '明细行' },
  { code: 3, label: '发票' },
]

export const LogicType = [
  { code: 1, label: '且' },
  { code: 2, label: '或' },
]

export const ApproverType = [
  { code: 1, label: '指定用户' },
  { code: 2, label: '指定角色' },
  { code: 3, label: '部门负责人' },
  { code: 4, label: '上级部门负责人' },
  { code: 5, label: '财务负责人' },
]

export const ApprovalAction = [
  { code: 0, label: '待处理' },
  { code: 1, label: '同意' },
  { code: 2, label: '驳回' },
  { code: 3, label: '转办' },
  { code: 4, label: '加签' },
]

const DICTS = {
  EnableStatus,
  DeleteFlag,
  YesNo,
  ExecuteResult,
  PermType,
  DataScope,
  Gender,
  ProjectStatus,
  ClaimType,
  ExpenseType,
  ClaimStatus,
  AuditResult,
  RiskLevel,
  CityLevel,
  LimitUnit,
  InvoiceType,
  OcrStatus,
  VerifyStatus,
  FileType,
  UseFlag,
  DuplicateFlag,
  RuleCategory,
  RuleAction,
  ValueType,
  RuleOperator,
  HitFlag,
  TargetType,
  LogicType,
  ApproverType,
  ApprovalAction,
}

export default DICTS
