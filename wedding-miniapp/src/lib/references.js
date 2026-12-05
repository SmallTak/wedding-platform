import { reactive } from 'vue'
/**
 * 作品浏览的全局筛选状态：items 参考图选择（持久化）、filter 首页带入的分类筛选、browseVersion 筛选版本号、pendingCategoryId 待跳作品页后生效的分类。
 */
export const selections = reactive({ items: uni.getStorageSync('wedding_references') || [], filter: null, browseVersion: 0, pendingCategoryId: null })
/**
 * 从首页点某个项目时调用：记下待生效分类并跳到作品列表页，由作品页初始化时消费。
 * @param {number|string} categoryId 项目/分类 id
 */
export function openCategory(categoryId) {
  selections.pendingCategoryId = categoryId || null
  uni.navigateTo({ url: '/pages/works/index' })
}
/**
 * 从首页分组入口带筛选跳作品页：把分组的分类集合、子项分类与服务选项打包进 selections.filter，并递增版本号触发作品页刷新。
 * @param {object} group 分组对象（含 label、categoryIds、options）
 * @param {object|null} [item] 分组内具体子项，可为空
 */
export function browse(group, item = null) {
  selections.filter = group ? {
    label: group.label,
    categoryIds: [...group.categoryIds],
    categoryId: item?.categoryId || null,
    categoryLabel: item?.label || '',
    services: group.options.map(option => ({ id: option.id, categoryId: option.categoryId })),
  } : null
  selections.browseVersion++
  uni.navigateTo({ url: '/pages/works/index' })
}
