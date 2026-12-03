// 表单草稿自动保存：localStorage 持久化，防抖写入，成功保存后清除。
// 只存可序列化字段（文本、id、id 数组等），不存 File 对象。
const DRAFT_PREFIX = "wedding-console:draft";

export function formDraftKey(scope, id) {
  return `${DRAFT_PREFIX}:${scope}:${id ?? "new"}`;
}

export function saveFormDraft(key, data) {
  try {
    localStorage.setItem(key, JSON.stringify({ savedAt: Date.now(), data }));
    return true;
  } catch {
    return false;
  }
}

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

export function clearFormDraft(key) {
  try {
    localStorage.removeItem(key);
  } catch {
    // 存储不可用时草稿功能静默失效，不影响正常保存流程
  }
}
