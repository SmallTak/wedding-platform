const groups = [
  {
    title: 'Beauty',
    names: ['主题妆造', '美妆私教', '美甲美睫', '色彩分析'],
    photos: [{ asset: 'makeup', name: '主题妆造' }],
  },
  {
    title: 'Style',
    names: ['风格诊断', '服装搭配', '摄影摄像'],
    photos: [{ asset: 'swatches', name: '色彩分析' }, { asset: 'gown', name: '服装搭配' }],
  },
  {
    title: 'Life',
    names: ['女子瑜伽', '空间收纳', '女性成长主题沙龙', '婚礼定制'],
    photos: [{ asset: 'gathering', name: '女性成长主题沙龙' }],
  },
]
const aliases = new Map([['女子塑形', '女子瑜伽'], ['女子塑性', '女子瑜伽'], ['化妆培训', '美妆私教']])

// 版式按项目名称排序，跳转只使用本次接口返回的分类 ID。
export function buildHomeCatalog(offerings = [], categories = []) {
  const active = new Map()
  function add(item) {
    if (item?.id == null || !item.name) return
    const name = aliases.get(item.name) || item.name
    if (!active.has(name)) active.set(name, { id: item.id, name })
  }
  offerings.forEach(add)
  // 官网不展示沙龙，小程序仅在公开分类中仍有该项时补上。
  add(categories.find(item => item.name === '女性成长主题沙龙'))

  const extra = new Map(active)
  const sections = []
  for (const group of groups) {
    const links = group.names.map(name => active.get(name)).filter(Boolean)
    if (!links.length) continue
    links.forEach(item => extra.delete(item.name))
    sections.push({
      title: group.title,
      links,
      photos: group.photos.map(photo => ({ ...photo, id: active.get(photo.name)?.id ?? null })),
    })
  }
  return { sections, additional: [...extra.values()] }
}
