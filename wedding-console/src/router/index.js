import { createRouter, createWebHistory } from 'vue-router'
import { pinia } from '../stores'
import { useAuthStore } from '../stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue'),
      meta: { title: '登录', public: true },
    },
    {
      path: '/setup',
      name: 'setup',
      component: () => import('../views/FirstLoginView.vue'),
      meta: { title: '完善账号', setup: true },
    },
    {
      path: '/',
      component: () => import('../layouts/ConsoleLayout.vue'),
      children: [
        {
          path: '',
          name: 'dashboard',
          component: () => import('../views/DashboardView.vue'),
          meta: { title: '工作台', permission: '/dashboard' },
        },
        {
          path: 'notifications',
          name: 'notifications',
          component: () => import('../views/NotificationsView.vue'),
          meta: { title: '站内消息', permission: '/notifications' },
        },
        {
          path: 'creators',
          name: 'creators',
          component: () => import('../views/CreatorAccountsView.vue'),
          meta: { title: '创作者', permission: '/accounts/creators' },
        },
        {
          path: 'customers',
          name: 'customers',
          component: () => import('../views/CustomerAccountsView.vue'),
          meta: { title: '客户账号', permission: '/accounts/customers' },
        },
        {
          path: 'accounts',
          name: 'admin-accounts',
          component: () => import('../views/AdminAccountsView.vue'),
          meta: { title: '账号管理', permission: '/accounts/admins' },
        },
        {
          path: 'collections',
          name: 'collections',
          component: () => import('../views/CollectionsView.vue'),
          meta: { title: '作品集', permission: '/content/collections' },
        },
        {
          path: 'collections/:collectionId/photos',
          name: 'collection-photos',
          component: () => import('../views/CollectionPhotosView.vue'),
          meta: { title: '图片管理', permission: '/content/collections' },
        },
        {
          path: 'reviews',
          name: 'reviews',
          component: () => import('../views/ReviewCenterView.vue'),
          meta: { title: '审核中心', permission: '/review/collections' },
        },
        {
          path: 'content-config',
          name: 'content-config',
          component: () => import('../views/ContentConfigView.vue'),
          meta: { title: '作品分类', permission: '/config/content' },
        },
        {
          path: 'feedback',
          name: 'feedback',
          component: () => import('../views/FeedbackView.vue'),
          meta: { title: '客户评价', permission: '/operations/feedback' },
        },
        {
          path: 'site-home',
          name: 'site-home',
          component: () => import('../views/SiteHomeView.vue'),
          meta: { title: '首页运营', permission: '/site/home' },
        },
        {
          path: 'shop',
          name: 'shop',
          component: () => import('../views/ProductsView.vue'),
          meta: { title: '糖诗甄选', permission: '/shop/products' },
        },
        {
          path: 'shop-orders',
          name: 'shop-orders',
          component: () => import('../views/ShopOrdersView.vue'),
          meta: { title: '甄选订单', permission: '/shop/products' },
        },
        {
          path: 'analytics',
          name: 'analytics',
          component: () => import('../views/AnalyticsView.vue'),
          meta: { title: '数据统计', permission: '/analytics' },
        },
        {
          path: 'help',
          name: 'help',
          component: () => import('../views/HelpView.vue'),
          meta: { title: '操作指引' },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

/**
 * 后台路由守卫：公开页已登录时跳回工作台/完善页；未登录跳登录并带回跳地址；
 * 资料未完善强制去完善页；无权限跳操作指引页。
 */
router.beforeEach(async (to) => {
  const auth = useAuthStore(pinia)
  if (to.meta.public) {
    return auth.token ? (auth.setupRequired ? '/setup' : '/') : true
  }
  if (!auth.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!auth.user) {
    try {
      await auth.fetchCurrentUser()
    } catch {
      auth.logout()
      return '/login'
    }
  }
  if (auth.setupRequired && !to.meta.setup) {
    return '/setup'
  }
  if (!auth.setupRequired && to.meta.setup) {
    return '/'
  }
  if (to.meta.permission && !auth.hasPermission(to.meta.permission)) {
    return to.path === '/help' ? true : '/help'
  }
  return true
})

/**
 * 路由后置处理：按路由 meta 更新页面标题。
 */
router.afterEach((to) => {
  document.title = `${to.meta.title || '工作台'} | 糖诗美学`
})

export default router
