const expiredMessage = '登录已过期，请重新登录后继续'
const changedMessage = '登录状态已变化，请重新操作'
const credentials = ['wedding_mini_token', 'wedding_mini_user', 'wedding_mini_expires_at']

function authError(message = expiredMessage, code = 'SESSION_EXPIRED') {
  return Object.assign(new Error(message), { status: 401, code })
}

// Credential rotation keeps the same generation; logout/account changes invalidate pending work.
export function createSessionClient({ state, storage, transport, authenticate, now = Date.now }) {
  let loginFlight = null
  const changed = () => authError(changedMessage, 'SESSION_CHANGED')
  const assertOwner = generation => { if (generation !== state.generation) throw changed() }
  const fresh = () => state.token && Date.parse(state.expiresAt) > now() + 30000

  function logout(message = '') {
    state.token = ''; state.user = null; state.expiresAt = ''; state.notice = message
    state.generation++
    loginFlight = null
    for (const key of [...credentials, 'wedding_booking_draft', 'wedding_booking_submission']) storage.removeStorageSync(key)
  }
  function invalidate(token, generation) {
    if (generation === state.generation && token === state.token) logout(expiredMessage)
    return authError()
  }
  function responseData(response) {
    if (response.statusCode >= 200 && response.statusCode < 300) return response.data
    if (response.statusCode === 401) throw authError()
    throw Object.assign(new Error(response.data?.message || '暂时无法完成操作，请重试'), {
      code: response.data?.code, status: response.statusCode,
    })
  }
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
  async function authorize() {
    if (!state.token) throw authError(state.notice || '请先登录后继续')
    const generation = state.generation
    if (loginFlight) await loginFlight
    else if (!fresh()) await login(true)
    assertOwner(generation)
    return state.token
  }
  async function ensureLogin() {
    if (!state.token) return login()
    await authorize()
    return state.user
  }
  async function restore() {
    if (state.token) await authorize()
  }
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
