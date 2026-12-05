const expiredMessage = '登录已过期，请重新登录后继续'
const changedMessage = '登录状态已变化，请重新操作'
const credentials = ['wedding_mini_token', 'wedding_mini_user', 'wedding_mini_expires_at']

/**
 * 构造统一登录态异常：带 status 401 与业务 code，供上层按 code 区分过期/已变化。
 * @param {string} [message] 提示文案，默认登录已过期
 * @param {string} [code] 错误码，默认 SESSION_EXPIRED
 * @returns {Error} 带 status/code 的异常对象
 */
function authError(message = expiredMessage, code = 'SESSION_EXPIRED') {
  return Object.assign(new Error(message), { status: 401, code })
}

// Credential rotation keeps the same generation; logout/account changes invalidate pending work.
export function createSessionClient({ state, storage, transport, authenticate, now = Date.now }) {
  let loginFlight = null
  /**
   * 生成「登录状态已变化」异常（SESSION_CHANGED），用于代次不一致时中断旧账号的异步流程。
   * @returns {Error} 登录态变化异常
   */
  const changed = () => authError(changedMessage, 'SESSION_CHANGED')
  /**
   * 断言当前仍是发起时的登录代次，换号/退出后直接抛 SESSION_CHANGED，防止旧账号结果落到新账号。
   * @param {number} generation 发起时的 state.generation
   */
  const assertOwner = generation => { if (generation !== state.generation) throw changed() }
  /**
   * 判断当前 token 是否还新鲜：存在且过期时间晚于现在 30 秒以上（留出请求耗时余量）。
   * @returns {boolean} token 是否可用且未临近过期
   */
  const fresh = () => state.token && Date.parse(state.expiresAt) > now() + 30000

  /**
   * 退出登录：清空 token/用户/过期时间、递增 generation 作废在途请求，并删除本地凭证与预约草稿/提交记录。
   * @param {string} [message] 退出后要展示的提示（如登录过期文案）
   */
  function logout(message = '') {
    state.token = ''; state.user = null; state.expiresAt = ''; state.notice = message
    state.generation++
    loginFlight = null
    for (const key of [...credentials, 'wedding_booking_draft', 'wedding_booking_submission']) storage.removeStorageSync(key)
  }
  /**
   * 后端返回 401 时作废会话：仅当 token 与代次仍是当前会话时才真正 logout，并返回统一过期异常供上层抛出。
   * @param {string} token 本次请求用的 token
   * @param {number} generation 本次请求发起时的代次
   * @returns {Error} 登录过期异常
   */
  function invalidate(token, generation) {
    if (generation === state.generation && token === state.token) logout(expiredMessage)
    return authError()
  }
  /**
   * 解析传输层响应：2xx 返回 data，401 转登录过期异常，其余状态按后端 message/code 抛业务异常。
   * @param {object} response transport 返回的原始响应
   * @returns {*} 响应 data
   */
  function responseData(response) {
    if (response.statusCode >= 200 && response.statusCode < 300) return response.data
    if (response.statusCode === 401) throw authError()
    throw Object.assign(new Error(response.data?.message || '暂时无法完成操作，请重试'), {
      code: response.data?.code, status: response.statusCode,
    })
  }
  /**
   * 登录/续期：并发复用同一在途登录；校验后端返回的 token/用户/过期时间；续期时若用户 id 变了视为换号并退出。首次登录递增 generation，续期不递增。
   * @param {boolean} [renew] true 表示用现有会话续期（不换代次、校验同一用户）
   * @returns {Promise<object>} 登录后的用户对象
   */
  function login(renew = false) {
    if (loginFlight) return loginFlight
    const generation = state.generation, previousId = state.user?.id
    const task = (async () => {
      try {
        const result = await authenticate()
        assertOwner(generation)
        if (!result.accessToken || !result.user?.id || !(Date.parse(result.expiresAt) > now())) {
          throw authError('登录未完成，请重新登录')
        }
        if (renew && String(result.user.id) !== String(previousId)) {
          logout(changedMessage)
          throw changed()
        }
        state.user = result.user; state.expiresAt = result.expiresAt; state.notice = ''
        state.token = result.accessToken
        if (!renew) state.generation++
        storage.setStorageSync(credentials[0], state.token)
        storage.setStorageSync(credentials[1], state.user)
        storage.setStorageSync(credentials[2], state.expiresAt)
        return result.user
      } catch (error) {
        // Keep the previous session on transient network errors, allowing a later retry.
        if (renew && generation === state.generation &&
          ([400, 401, 403].includes(error.status) || error.code === 'WECHAT_LOGIN_UNAVAILABLE')) {
          logout(expiredMessage)
          throw authError()
        }
        throw error
      }
    })()
    loginFlight = task
    task.finally(() => { if (loginFlight === task) loginFlight = null }).catch(() => {})
    return task
  }
  /**
   * 取可用 token：无 token 直接抛未登录；有在途登录先等它完成，token 不新鲜则先续期；期间换号则中断。
   * @returns {Promise<string>} 当前可用 token
   */
  async function authorize() {
    if (!state.token) throw authError(state.notice || '请先登录后继续')
    const generation = state.generation
    if (loginFlight) await loginFlight
    else if (!fresh()) await login(true)
    assertOwner(generation)
    return state.token
  }
  /**
   * 确保已登录：没 token 就走完整登录，有 token 则走 authorize 续期校验，最后返回当前用户。
   * @returns {Promise<object>} 当前用户对象
   */
  async function ensureLogin() {
    if (!state.token) return login()
    await authorize()
    return state.user
  }
  /**
   * App 回到前台时恢复会话：本地有 token 就 authorize 一次（必要时自动续期），没有则什么都不做。
   * @returns {Promise<void>}
   */
  async function restore() {
    if (state.token) await authorize()
  }
  /**
   * 带登录态的统一请求：未授权请求直接发；授权请求先 authorize 拿 token，GET/HEAD 遇 401 只续期重发一次，写操作（支付/下单/改资料）绝不重放，避免重复提交。
   * @param {string} path 接口相对路径
   * @param {string} [method] HTTP 方法，默认 GET
   * @param {*} [data] 请求体/参数
   * @param {boolean} [authenticated] 是否需要带 token
   * @returns {Promise<*>} 响应 data
   */
  async function request(path, method = 'GET', data, authenticated = false) {
    if (!authenticated) return responseData(await transport(path, method, data, ''))
    const generation = state.generation
    let token = await authorize()
    assertOwner(generation)
    let response = await transport(path, method, data, token)
    assertOwner(generation)
    if (response.statusCode === 401 && ['GET', 'HEAD'].includes(method)) {
      // Retry only a read, once. Payment/order/profile mutations are never replayed.
      if (state.token === token) await login(true)
      assertOwner(generation)
      token = state.token
      response = await transport(path, method, data, token)
      assertOwner(generation)
    }
    if (response.statusCode === 401) throw invalidate(token, generation)
    return responseData(response)
  }
  return { request, login: () => login(), logout: () => logout(), ensureLogin, restore, authorize, invalidate }
}
