<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  BarChart3,
  Bell,
  CircleUserRound,
  HelpCircle,
  Images,
  LayoutDashboard,
  LayoutTemplate,
  LogOut,
  Menu,
  MessageSquareText,
  ShieldCheck,
  FolderTree,
  ShoppingBag,
  MessageSquareHeart,
  UsersRound,
  X,
} from '@lucide/vue'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'
import { useNotificationStore } from '../stores/notifications'
import BrandLogo from '../components/BrandLogo.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()
const serviceOnline = ref(false)
const mobileMenuOpen = ref(false)
const mobileMenuTrigger = ref(null)
const mobileNavigation = ref(null)

watch(() => route.fullPath, () => { mobileMenuOpen.value = false })

const navItems = [
  { label: '工作台', to: '/', icon: LayoutDashboard, permission: '/dashboard', route: 'dashboard' },
  {
    label: '作品集',
    to: '/collections',
    icon: Images,
    permission: '/content/collections',
    routes: ['collections', 'collection-photos'],
  },
  { label: '审核中心', to: '/reviews', icon: ShieldCheck, permission: '/review/collections', route: 'reviews' },
  { label: '客户账号', to: '/customers', icon: CircleUserRound, permission: '/accounts/customers', route: 'customers' },
  { label: '账号管理', to: '/accounts', icon: ShieldCheck, permission: '/accounts/admins', route: 'admin-accounts' },
  { label: '糖诗甄选', to: '/shop', icon: ShoppingBag, permission: '/shop/products', route: 'shop' },
  { label: '甄选订单', to: '/shop-orders', icon: MessageSquareHeart, permission: '/shop/products', route: 'shop-orders' },
  { label: '作品分类', to: '/content-config', icon: FolderTree, permission: '/config/content', route: 'content-config' },
  { label: '客户评价', to: '/feedback', icon: MessageSquareText, permission: '/operations/feedback', route: 'feedback' },
  { label: '首页运营', to: '/site-home', icon: LayoutTemplate, permission: '/site/home', route: 'site-home' },
  { label: '数据统计', to: '/analytics', icon: BarChart3, permission: '/analytics', route: 'analytics' },
]

const visibleNavItems = computed(() => navItems.filter((item) => auth.hasPermission(item.permission)))
const pageTitle = computed(() => route.meta.title || '工作台')
const accountLabel = computed(() => (auth.user?.accountType === 'ADMIN' ? '管理员' : '创作者'))
const today = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
}).format(new Date())

onMounted(async () => {
  if (auth.hasPermission('/notifications')) {
    notifications.refreshUnreadCount().catch(() => {})
  }
  try {
    const response = await http.get('/public/status')
    serviceOnline.value = response.data?.status === 'UP'
  } catch {
    serviceOnline.value = false
  }
})

/**
 * 判断导航项是否处于当前路由（支持一个导航对应多个路由名）。
 * @param {Object} item 导航项配置
 * @returns {boolean} 是否高亮
 */
function isActive(item) {
  if (item.routes) return item.routes.includes(route.name)
  return item.route ? route.name === item.route : false
}

/**
 * 关闭移动端菜单，可选把焦点还给菜单按钮。
 * @param {boolean} [restoreFocus] 是否恢复焦点到菜单触发按钮
 */
function closeMobileMenu(restoreFocus = false) {
  if (!mobileMenuOpen.value) return
  mobileMenuOpen.value = false
  if (restoreFocus) mobileMenuTrigger.value?.focus()
}

/**
 * 展开/收起移动端菜单，展开时把焦点移到第一个导航链接。
 * @returns {Promise<void>}
 */
async function toggleMobileMenu() {
  mobileMenuOpen.value = !mobileMenuOpen.value
  if (mobileMenuOpen.value) {
    await nextTick()
    mobileNavigation.value?.querySelector('a')?.focus()
  }
}

/**
 * 退出后台登录并回到登录页。
 */
function logout() {
  auth.logout()
  router.replace('/login')
}
</script>

<template>
  <div class="console-shell" @keydown.esc="closeMobileMenu(true)">
    <aside class="sidebar">
      <RouterLink class="console-brand" to="/" aria-label="糖诗美学工作台">
        <BrandLogo />
      </RouterLink>

      <nav class="console-nav" aria-label="工作台导航">
        <RouterLink
          v-for="item in visibleNavItems"
          :key="item.label"
          :to="item.to"
          :class="{ active: isActive(item) }"
          :title="item.label"
          :aria-label="item.label"
          :aria-current="isActive(item) ? 'page' : undefined"
        >
          <component :is="item.icon" :size="18" />
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>

      <div class="sidebar-user">
        <img v-if="auth.user?.avatarPath" :src="auth.user.avatarPath" alt="" />
        <CircleUserRound v-else :size="30" />
        <div>
          <strong>{{ auth.user?.displayName || auth.user?.mobile }}</strong>
          <span>{{ accountLabel }}</span>
        </div>
      </div>
      <button
        ref="mobileMenuTrigger"
        class="header-icon mobile-nav-trigger"
        type="button"
        :aria-label="mobileMenuOpen ? '关闭导航' : '打开导航'"
        :aria-expanded="mobileMenuOpen"
        aria-controls="mobile-navigation"
        @click="toggleMobileMenu"
      >
        <X v-if="mobileMenuOpen" :size="19" />
        <Menu v-else :size="19" />
        <span>导航</span>
      </button>
    </aside>

    <div class="console-main">
      <header class="console-header">
        <div class="console-heading">
          <nav class="console-breadcrumb" aria-label="当前位置">
            <span>管理工作台</span>
            <template v-if="route.name === 'collection-photos'">
              <span aria-hidden="true">/</span>
              <RouterLink to="/collections">作品集</RouterLink>
            </template>
            <span aria-hidden="true">/</span>
            <span aria-current="page">{{ pageTitle }}</span>
          </nav>
          <div class="console-title">
            <h1>{{ pageTitle }}</h1>
            <p>{{ today }}</p>
          </div>
        </div>
        <div class="console-actions">
          <span class="api-state" :class="{ online: serviceOnline }">
            {{ serviceOnline ? '服务正常' : '连接中' }}
          </span>
          <RouterLink
            v-if="auth.hasPermission('/notifications')"
            class="header-icon"
            to="/notifications"
            aria-label="站内消息"
            title="站内消息"
          >
            <Bell :size="19" />
            <i v-if="notifications.unreadCount > 0"></i>
          </RouterLink>
          <RouterLink class="header-icon" to="/help" aria-label="操作指引" title="操作指引">
            <HelpCircle :size="19" />
          </RouterLink>
          <button class="header-icon" type="button" aria-label="退出登录" title="退出登录" @click="logout">
            <LogOut :size="18" />
          </button>
        </div>
      </header>

      <button v-if="mobileMenuOpen" class="mobile-nav-backdrop" type="button" tabindex="-1" aria-label="关闭导航" @click="closeMobileMenu(true)"></button>
      <nav v-if="mobileMenuOpen" id="mobile-navigation" ref="mobileNavigation" class="mobile-navigation" aria-label="手机端工作台导航">
        <RouterLink
          v-for="item in visibleNavItems"
          :key="item.label"
          :to="item.to"
          :class="{ active: isActive(item) }"
          :aria-current="isActive(item) ? 'page' : undefined"
          @click="closeMobileMenu()"
        >
          <component :is="item.icon" :size="18" />
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>

      <RouterView />
    </div>
  </div>
</template>
