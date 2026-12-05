import { createSSRApp } from 'vue'
import App from './App.vue'
/**
 * uni-app 应用入口：用 createSSRApp 创建根组件 App，供各端运行时挂载。
 * @returns {{app: object}} 包含 Vue app 实例的对象
 */
export function createApp() { return { app: createSSRApp(App) } }
