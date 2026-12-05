import { createPinia } from 'pinia'

/**
 * 后台全局 Pinia 实例，路由守卫在组件外访问 store 时也复用此实例。
 */
export const pinia = createPinia()
