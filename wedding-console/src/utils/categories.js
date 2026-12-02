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

export function categoryPath(category, categories) {
  const parent = categories.find(item => item.id === category?.parentId)
  return parent ? `${parent.name} / ${category.name}` : category?.name || ''
}
