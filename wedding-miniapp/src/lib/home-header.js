// Keep the wordmark clear of the native status bar and WeChat menu capsule.
export function homeHeaderLayout(windowInfo = {}, capsule = null) {
  const width = Number(windowInfo.windowWidth) || 375
  const statusHeight = Math.max(0, Number(windowInfo.statusBarHeight) || 0)
  const gutter = width * 36 / 750
  const hasCapsule = capsule && capsule.width > 0 && capsule.height > 0
    && capsule.top >= statusHeight && capsule.left > gutter + 12 && capsule.right <= width
  const contentRight = hasCapsule ? capsule.left - 12 : width - gutter
  const logoWidth = Math.min(144, contentRight - gutter)
  const logoHeight = logoWidth / 3
  const center = hasCapsule ? capsule.top - statusHeight + capsule.height / 2 : 24
  const logoTop = Math.max(0, center - logoHeight / 2)
  return {
    statusHeight,
    gutter,
    logoWidth,
    logoHeight,
    logoTop,
    rowHeight: Math.max(48, logoTop + logoHeight) + 12,
  }
}
