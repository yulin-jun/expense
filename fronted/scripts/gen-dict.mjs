#!/usr/bin/env node
/**
 * 由后端字典枚举生成前端兜底常量 src/constants/dict.js
 *
 * 后端字典不落库，全部来自 com.backend.dict 下 7 个模块类中的枚举。
 * 每次后端枚举变更后执行：npm run gen:dict
 *
 * 解析约定：
 *   模块类按 MODULES 顺序扫描，枚举形如
 *     public enum Xxx implements CodeDict<Integer> { A(1, "标签"), ...; }
 *   code 类型可能是 Integer 或 String（如 RuleOperator），统一按字面量原样输出。
 */
import { readFileSync, writeFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = dirname(fileURLToPath(import.meta.url))
const ROOT = resolve(__dirname, '..')
const BACKEND_DICT_DIR = resolve(ROOT, '../backend/src/main/java/com/backend/dict')
const OUTPUT = resolve(ROOT, 'src/constants/dict.js')

const MODULES = [
  'CommonDict',
  'OrgDict',
  'ProjectDict',
  'ClaimDict',
  'InvoiceDict',
  'RuleDict',
  'FlowDict'
]

/** 拆分枚举构造参数，忽略字符串内的逗号 */
function splitArgs(raw) {
  const args = []
  let current = ''
  let inString = false

  for (let i = 0; i < raw.length; i += 1) {
    const ch = raw[i]

    if (ch === '"') {
      inString = !inString
      current += ch
      continue
    }

    if (ch === ',' && !inString) {
      args.push(current.trim())
      current = ''
      continue
    }

    current += ch
  }

  if (current.trim()) args.push(current.trim())
  return args
}

/** 解析单个 Java 文件内的全部字典枚举 */
function parseModule(source, moduleName) {
  const result = []
  const enumRe = /public\s+enum\s+(\w+)\s+implements\s+CodeDict<(\w*)>\s*\{/g

  let match
  while ((match = enumRe.exec(source)) !== null) {
    const name = match[1]
    const rest = source.slice(match.index + match[0].length)

    // 枚举常量区以第一个分号结束（其后是字段与方法声明）
    const end = rest.indexOf(';')
    const constantBlock = end === -1 ? rest : rest.slice(0, end)

    const items = []
    const itemRe = /^\s*([A-Z][A-Z0-9_]*)\s*\(([^)]*)\)/gm
    let item

    while ((item = itemRe.exec(constantBlock)) !== null) {
      const args = splitArgs(item[2])
      if (args.length < 2) continue

      const codeLiteral = args[0]
      const label = args[1].replace(/^["']|["']$/g, '')

      let code
      if (/^-?\d+$/.test(codeLiteral)) {
        code = Number(codeLiteral)
      } else if (/^["'].*["']$/.test(codeLiteral)) {
        code = codeLiteral.slice(1, -1)
      } else {
        console.warn(`  ! ${moduleName}.${name} 的 code「${codeLiteral}」无法解析，已跳过`)
        continue
      }

      items.push({ code, label })
    }

    if (items.length) {
      result.push({ name, items })
    }
  }

  return result
}

function main() {
  const dicts = []

  for (const moduleName of MODULES) {
    const file = resolve(BACKEND_DICT_DIR, `${moduleName}.java`)

    let source
    try {
      source = readFileSync(file, 'utf8')
    } catch {
      console.error(`未找到后端字典文件：${file}`)
      process.exit(1)
    }

    const parsed = parseModule(source, moduleName)
    if (!parsed.length) {
      console.warn(`  ! ${moduleName} 未解析到枚举，请检查文件格式`)
    }
    dicts.push(...parsed)
  }

  const totalItems = dicts.reduce((acc, dict) => acc + dict.items.length, 0)

  const lines = []
  lines.push('/**')
  lines.push(' * 字典兜底常量 —— 由 scripts/gen-dict.mjs 自动生成，请勿手工修改。')
  lines.push(' *')
  lines.push(' * 数据来源：后端 com.backend.dict 下 7 个模块类中的枚举。')
  lines.push(' * 运行时以 GET /dict/all 的返回值为唯一事实来源；本文件仅在接口不可用时')
  lines.push(' * 用于渲染下拉与标签，避免页面白屏。后端枚举变更后执行：npm run gen:dict')
  lines.push(' *')
  lines.push(` * 合计 ${dicts.length} 个字典 / ${totalItems} 项。`)
  lines.push(' */')
  lines.push('')

  for (const { name, items } of dicts) {
    lines.push(`export const ${name} = [`)
    for (const item of items) {
      const code = typeof item.code === 'number' ? item.code : `'${item.code}'`
      lines.push(`  { code: ${code}, label: '${item.label}' },`)
    }
    lines.push(']')
    lines.push('')
  }

  lines.push('const DICTS = {')
  for (const { name } of dicts) {
    lines.push(`  ${name},`)
  }
  lines.push('}')
  lines.push('')
  lines.push('export default DICTS')
  lines.push('')

  writeFileSync(OUTPUT, lines.join('\n'), 'utf8')

  console.log(`已生成 ${OUTPUT}`)
  console.log(`字典 ${dicts.length} 个，条目 ${totalItems} 项`)
}

main()
