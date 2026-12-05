// 表单草稿自动保存：localStorage 持久化，防抖写入，成功保存后清除。
// 只存可序列化字段（文本、id、id 数组等），不存 File 对象。
const DRAFT_PREFIX = "wedding-console:draft";

/**
 * 拼表单草稿的 localStorage 键：按作用域与记录 id 区分，新建记录用 new。
 * @param {string} scope 草稿作用域，如 collection
 * @param {number|string|null} id 记录 id，新建时传空
 * @returns {string} 草稿存储键
 */
export function formDraftKey(scope, id) {
  return `${DRAFT_PREFIX}:${scope}:${id ?? "new"}`;
}

/**
 * 把表单快照连同保存时间写入 localStorage；存储不可用时静默失败返回 false。
 * @param {string} key 草稿存储键（formDraftKey 生成）
 * @param {Object} data 可序列化的表单字段快照
 * @returns {boolean} 是否保存成功
 */
export function saveFormDraft(key, data) {
  try {
    localStorage.setItem(key, JSON.stringify({ savedAt: Date.now(), data }));
    return true;
  } catch {
    return false;
  }
}

/**
 * 读取并校验草稿：无草稿、解析失败或结构不含 data 时返回 null。
 * @param {string} key 草稿存储键
 * @returns {Object|null} 含 savedAt 与 data 的草稿对象或 null
 */
export function loadFormDraft(key) {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object" || !("data" in parsed)) return null;
    return parsed;
  } catch {
    return null;
  }
}

/**
 * 清除指定草稿（保存成功或主动放弃时调用）；存储不可用时静默忽略。
 * @param {string} key 草稿存储键
 */
export function clearFormDraft(key) {
  try {
    localStorage.removeItem(key);
  } catch {
    // 存储不可用时草稿功能静默失效，不影响正常保存流程
  }
}
