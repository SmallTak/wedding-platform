import { defineConfig, loadEnv } from 'vite'
import uniModule from '@dcloudio/vite-plugin-uni'
const uni = uniModule.default || uniModule
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    plugins: [uni(), {
      name: 'wedding-miniapp-appid',
      generateBundle(_, bundle) {
        const project = bundle['project.config.json']
        if (project && env.VITE_WECHAT_APP_ID) {
          const value = JSON.parse(String(project.source))
          value.appid = env.VITE_WECHAT_APP_ID
          project.source = JSON.stringify(value, null, 2)
        }
      },
    }],
    server: { proxy: { '/api': { target: env.MINI_DEV_BACKEND || 'http://127.0.0.1:8080', changeOrigin: true }, '/media': { target: env.MINI_DEV_BACKEND || 'http://127.0.0.1:8080', changeOrigin: true } } },
  }
})
