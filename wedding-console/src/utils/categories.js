/**
 * 把扁平分类列表组装成树（供级联/树选择器使用）：节点带 label/value，
 * 已保留的分类或不允许选父级时的不可选父级会被禁用。
 * @param {Array} categories 扁平分类数组，含 id、name、parentId
 * @param {boolean} [selectParents] 是否允许选择父级分类，默认允许
 * @returns {Array} 根节点数组（子节点挂在 children 下）
 */
export function categoryTree(categories, selectParents = true) {
  const byId = new Map(categories.map(item => [item.id, { ...item, label: item.name, value: item.id,
    disabled: Boolean(item.retained) || (!selectParents && item.selectable === false),
  }]))
  const roots = []
  for (const item of categories) {
    const node = byId.get(item.id)
    const parent = byId.get(item.parentId)
    if (parent) (parent.children ||= []).push(node)
    else roots.push(node)
  }
  return roots
}

/**
 * 拼分类的父子路径文案，如「父分类 / 子分类」；无父级时只显示自身名称。
 * @param {Object} category 当前分类
 * @param {Array} categories 全部分类（用于查父级）
 * @returns {string} 路径文案
 */
export function categoryPath(category, categories) {
  const parent = categories.find(item => item.id === category?.parentId)
  return parent ? `${parent.name} / ${category.name}` : category?.name || ''
}
