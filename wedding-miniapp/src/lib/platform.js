// Keep each API statically visible to uni-app's H5/WeChat compiler.
export const inquiryStorage = {
  getStorageSync: key => uni.getStorageSync(key),
  setStorageSync: (key, value) => uni.setStorageSync(key, value),
  removeStorageSync: key => uni.removeStorageSync(key),
}
export const navigation = {
  navigateTo: options => uni.navigateTo(options),
  switchTab: options => uni.switchTab(options),
}
