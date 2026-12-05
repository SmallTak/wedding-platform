// Keep each API statically visible to uni-app's H5/WeChat compiler.
export const inquiryStorage = {
  getStorageSync: key => uni.getStorageSync(key),
  setStorageSync: (key, value) => uni.setStorageSync(key, value),
  removeStorageSync: key => uni.removeStorageSync(key),
}
/**
 * 页面跳转适配层：静态暴露 uni.navigateTo / uni.switchTab，理由同 inquiryStorage。
 */
export const navigation = {
  navigateTo: options => uni.navigateTo(options),
  switchTab: options => uni.switchTab(options),
}
