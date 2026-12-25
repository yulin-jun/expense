import fs from 'node:fs'
import { fileURLToPath, URL } from 'node:url'

import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

const BACKEND_YML = fileURLToPath(new URL('../backend/src/main/resources/application.yml', import.meta.url))

/**
 * 从后端 application.yml 读取 server.port，让开发态代理自动跟随端口变化。
 * 支持两种写法：port: 3000 与 port: ${SERVER_PORT:8080}（环境变量优先）。
 * 读不到时回退 8080，不影响启动。
 *
 * @returns {number}
 */
function readBackendPort(fallback = 8080) {
  try {
    const yml = fs.readFileSync(BACKEND_YML, 'utf8')
    // 按顶格键切块，只取 server 段，避免误读 spring 等段内的同名键
    const serverBlock = yml.split(/^(?=\S)/m).find((block) => block.startsWith('server:'))
    if (!serverBlock) return fallback

    const line = serverBlock.match(/^\s+port:\s*(.+)$/m)
    if (!line) return fallback

    const raw = line[1].trim()
    // ${SERVER_PORT:8080} —— 占位符形式，环境变量优先
    const placeholder = raw.match(/^\$\{[A-Za-z_][A-Za-z0-9_]*:(\d+)\}$/)
    if (placeholder) {
      return Number(process.env.SERVER_PORT || placeholder[1])
    }

    const port = Number(raw)
    return Number.isInteger(port) && port > 0 ? port : fallback
  } catch {
    return fallback
  }
}

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const backendPort = readBackendPort()

  return {
    plugins: [vue()],

    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      }
    },

    server: {
      port: 5318,
      open: true,
      proxy: {
        // 后端接口统一以 /api 为前缀，转发时保持不变（不做 rewrite）
        // 目标默认取自 application.yml 的 server.port，改端口无需同步此处
        '/api': {
          target: env.VITE_PROXY_TARGET || `http://localhost:${backendPort}`,
          changeOrigin: true
        }
      }
    },

    build: {
      // 直接输出到后端静态资源目录：后端启动后，server.port 所在端口即为页面入口
      outDir: '../backend/src/main/resources/static',
      // outDir 在工程根目录之外，Vite 默认不会清空，必须显式开启
      emptyOutDir: true,
      chunkSizeWarningLimit: 1500,
      rollupOptions: {
        output: {
          manualChunks: {
            vue: ['vue', 'vue-router', 'pinia'],
            element: ['element-plus', '@element-plus/icons-vue']
          }
        }
      }
    }
  }
})
