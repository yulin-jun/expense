/**
 * JWT 载荷解析（仅解 base64url，不做签名校验）
 *
 * 后端 JwtUtil.genToken 将业务数据写入顶层 claim `claims`：
 *   { claims: { id, username }, exp, ... }
 * 因此这里优先取 payload.claims，取不到再回退到 payload 本身，
 * 兼容后续改用扁平 claim 结构的可能。
 *
 * @param {string} token 完整 JWT 串
 * @returns {{ id: number, username: string, exp?: number } | null}
 */
export function parseJwt(token) {
  if (!token || typeof token !== 'string') return null

  const segments = token.split('.')
  if (segments.length < 2) return null

  try {
    const base64 = segments[1].replace(/-/g, '+').replace(/_/g, '/')
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=')
    const binary = atob(padded)

    // 中文用户名需按 UTF-8 还原，避免 atob 输出 Latin-1 乱码
    const json = JSON.parse(
      decodeURIComponent(
        binary
          .split('')
          .map((ch) => '%' + ch.charCodeAt(0).toString(16).padStart(2, '0'))
          .join('')
      )
    )

    const claims = json.claims ?? json
    if (claims.id == null) return null

    return {
      id: Number(claims.id),
      username: String(claims.username ?? ''),
      exp: json.exp ? Number(json.exp) : undefined
    }
  } catch {
    return null
  }
}

/**
 * 判断 JWT 是否已过期（无 exp 时视为未过期，交由后端 401 兜底）
 * @param {string} token
 */
export function isTokenExpired(token) {
  const claims = parseJwt(token)
  if (!claims || !claims.exp) return false
  return claims.exp * 1000 <= Date.now()
}
