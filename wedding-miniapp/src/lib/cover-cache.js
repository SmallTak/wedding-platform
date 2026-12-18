const KEY = 'tangshi_home_cover_v1'
const DAY = 24 * 60 * 60 * 1000

// Native images can render wxfile:// paths. Match background-size: cover and
// background-position so the cached image keeps the editor's focal point.
export function coverStyle(slide, screen) {
  const ratio = slide.width * screen.windowHeight / (slide.height * screen.windowWidth)
  const width = Math.max(1, ratio), height = Math.max(1, 1 / ratio)
  return {
    width: width * 100 + '%', height: height * 100 + '%',
    left: (1 - width) * slide.x + '%', top: (1 - height) * slide.y + '%',
  }
}

export function createCoverCache(platform) {
  const fs = platform.getFileSystemManager()
  const prefix = platform.env.USER_DATA_PATH + '/ts-cover-'
  let entries = []
  const pending = new Set()

  function remove(path) {
    if (typeof path !== "string" || !path.startsWith(prefix) || !/^\d+-\d+\.img$/.test(path.slice(prefix.length))) return
    try { fs.unlink({ filePath: path, fail() {} }) } catch {}
  }
  function persist() {
    try {
      platform.setStorageSync(KEY, entries.filter(item => item.local))
    } catch {
      try { platform.removeStorageSync(KEY) } catch {}
    }
  }
  function read() {
    try {
      const stored = platform.getStorageSync(KEY)
      if (!Array.isArray(stored)) return []
      entries = stored.slice(0, 5).filter(item => {
        try {
          if (item.local.startsWith(prefix) && item.width > 0 && item.height > 0 &&
              Date.now() - item.savedAt < DAY) {
            fs.accessSync(item.local)
            return true
          }
          remove(item.local)
        } catch {}
        return false
      })
      if (entries.length !== stored.length) persist()
      return entries.map(item => ({ ...item }))
    } catch { return [] }
  }

  function sync(slides) {
    const old = entries
    entries = slides.map(slide => {
      const previous = old.find(item => item.id === slide.id && item.src === slide.src &&
        Date.now() - item.savedAt < DAY)
      return { ...previous, ...slide }
    })
    persist()
    for (const item of old) {
      if (item.local && !entries.some(next => next.local === item.local)) remove(item.local)
    }
    return entries.map(item => ({ ...item }))
  }

  function invalidate(path) {
    for (const item of entries) {
      if (item.local === path) delete item.local
    }
    persist()
    remove(path)
  }

  // Only copy public previews that actually rendered. A late download must
  // never bring back a photo removed by a newer homepage response.
  async function save({ id, src }) {
    const match = () => entries.find(item => item.id === id && item.src === src)
    if (!match() || match().local || pending.has(src) || !/^https:\/\/[^?#]+$/.test(src)) return
    pending.add(src)
    try {
      const image = await new Promise((success, fail) => platform.getImageInfo({ src, success, fail }))
      if (!match() || !image.width || !image.height || fs.statSync(image.path).size > 4 * 1024 * 1024) return
      const local = prefix + Date.now() + '-' + Math.floor(Math.random() * 1e9) + '.img'
      await new Promise((success, fail) => fs.copyFile({ srcPath: image.path, destPath: local, success, fail }))
      const entry = match()
      if (!entry || entry.local) return remove(local)
      Object.assign(entry, { local, width: image.width, height: image.height, savedAt: Date.now() })
      persist()
    } catch {
      // Domain restrictions or a full disk must never block online playback.
    } finally {
      pending.delete(src)
    }
  }
  return { read, sync, save, invalidate }
}

export let coverCache
// #ifdef MP-WEIXIN
if (typeof wx !== 'undefined' && wx.getFileSystemManager) coverCache = createCoverCache(wx)
// #endif
