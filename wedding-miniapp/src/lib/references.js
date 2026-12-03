import { reactive } from 'vue'
export const selections = reactive({ items: uni.getStorageSync('wedding_references') || [], filter: null, browseVersion: 0, pendingCategoryId: null })
export function toggleReference(work) {
  const i = selections.items.findIndex(item => item.id === work.id)
  if (i >= 0) selections.items.splice(i, 1)
  else {
    if (selections.items.length >= 12) throw new Error('最多选择 12 个参考作品')
    selections.items.push({ id: work.id, title: work.title, coverPreviewUrl: work.coverPreviewUrl, category: work.category })
  }
  uni.setStorageSync('wedding_references', [...selections.items])
}
export function openCategory(categoryId) {
  selections.pendingCategoryId = categoryId || null
  uni.navigateTo({ url: '/pages/works/index' })
}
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
export function book(serviceId = '', work = null) {
  if (work && !selections.items.some(item => item.id === work.id) && selections.items.length < 12) toggleReference(work)
  const categoryId = work?.category?.id
  if (!serviceId && categoryId) serviceId = selections.filter?.services.find(item => item.categoryId === categoryId)?.id || ''
  uni.navigateTo({ url: `/pages/booking/index?serviceId=${encodeURIComponent(serviceId)}${work ? `&sourceId=${work.id}` : ''}` })
}
