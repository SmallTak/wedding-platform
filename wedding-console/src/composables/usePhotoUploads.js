import { computed, onBeforeUnmount, ref } from 'vue'
import SparkMD5 from 'spark-md5'
import { photoApi } from '../api/content'
import { apiErrorMessage } from '../utils/content'

const pendingStates = ['PREPARING', 'UPLOADING', 'CONFIRMING', 'QUEUED', 'PROCESSING']
const labels = {
  PREPARING: '正在准备图片', UPLOADING: '正在上传', CONFIRMING: '上传完成，正在确认',
  QUEUED: '上传完成，等待处理', PROCESSING: '上传完成，正在生成预览图', SUCCESS: '已完成',
  FAILED: '处理失败', TRANSFER_FAILED: '上传中断', INTERRUPTED: '上传待确认', EXPIRED: '上传已过期',
}

/**
 * 分片计算文件 MD5 并转 base64，供服务端校验直传内容一致性（大文件不整块读入内存）。
 * @param {File} file 待校验的图片文件
 * @returns {Promise<string>} base64 编码的 MD5
 */
async function checksum(file) {
  const hash = new SparkMD5.ArrayBuffer()
  for (let offset = 0; offset < file.size; offset += 2 * 1024 * 1024) {
    hash.append(await file.slice(offset, offset + 2 * 1024 * 1024).arrayBuffer())
  }
  return btoa(hash.end(true))
}

// Use a separate request: never send the application's Bearer token or cookies to object storage.
function transfer(grant, file, progress, controllers) {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest()
    controllers.add(request)
    request.open('PUT', grant.uploadUrl)
    request.timeout = 15 * 60 * 1000
    for (const [name, value] of Object.entries(grant.headers)) request.setRequestHeader(name, value)
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) progress(Math.round(event.loaded / event.total * 100))
    }
    request.onload = () => request.status >= 200 && request.status < 300
      ? resolve() : reject(new Error('图片上传未完成，请重试'))
    request.onerror = () => reject(new Error('网络连接中断，请重试上传'))
    request.ontimeout = () => reject(new Error('上传超时，请检查网络后重试'))
    request.onabort = () => reject(new Error('上传已中断'))
    request.onloadend = () => controllers.delete(request)
    request.send(file)
  })
}

/**
 * 图片直传组合式函数：管理上传任务队列、直传对象存储、进度轮询与重试/移除，
 * 并在组件卸载时中断在途请求、拦截误关页面。
 * @param {number|string} collectionId 作品集 id
 * @param {Function} onCompleted 有图片处理完成时的回调（通常刷新照片列表）
 * @returns {Object} 任务列表、状态计算属性与 addFiles/refreshUploads/retry/dismiss 等操作
 */
export function usePhotoUploads(collectionId, onCompleted) {
  const uploads = ref([])
  const syncing = ref(false)
  const syncError = ref('')
  const files = new Map()
  const controllers = new Set()
  let timer
  let disposed = false
  const uploading = computed(() => uploads.value.some(row => pendingStates.includes(row.status)))
  const transferring = computed(() => uploads.value.some(row => ['PREPARING', 'UPLOADING', 'CONFIRMING'].includes(row.status)))
  /**
   * 把上传任务状态枚举映射为中文进度文案，未知状态原样返回。
   * @param {Object} row 上传任务行
   * @returns {string} 状态文案
   */
  const uploadLabel = row => labels[row.status] || row.status

  /**
   * 按需安排下一次进度轮询（3 秒后）：仅当有进行中任务、待确认的中断任务或同步报错时才轮询。
   */
  function schedule() {
    clearTimeout(timer)
    const uncertain = uploads.value.some(row => row.id && row.status === 'TRANSFER_FAILED')
    if (!disposed && (uploading.value || uncertain || syncError.value)) timer = setTimeout(refreshUploads, 3000)
  }

  /**
   * 拉取服务端上传任务并与本地行合并：新任务补行、已完成触发刷新回调，
   * 本地传输失败状态不被服务端的 UPLOADING 覆盖以便用户重试。
   * @returns {Promise<void>}
   */
  async function refreshUploads() {
    if (disposed || syncing.value) return
    syncing.value = true
    try {
      const { data } = await photoApi.uploads(collectionId)
      if (disposed) return
      let completed = false
      for (const job of data) {
        let row = uploads.value.find(item => item.id === job.id || item.key === job.requestId)
        if (!row) {
          // Finished photos already appear in the ordinary gallery on initial load.
          if (job.status === 'SUCCESS') continue
          row = { ...job, key: job.requestId, progress: 0 }
          if (job.status === 'UPLOADING') row.status = 'INTERRUPTED'
          uploads.value.push(row)
          continue
        }
        if (row.busy) continue
        if (job.status === 'SUCCESS' && row.status !== 'SUCCESS') {
          completed = true
          files.delete(row.key)
        }
        // Keep local transfer failures actionable without pretending a transfer is still running.
        if (job.status === 'UPLOADING' && ['TRANSFER_FAILED', 'INTERRUPTED'].includes(row.status)) continue
        Object.assign(row, job)
      }
      syncError.value = ''
      if (completed) await onCompleted()
    } catch {
      syncError.value = '暂时无法获取处理进度，正在自动重连。已上传的图片会继续处理。'
    } finally {
      syncing.value = false
      if (!disposed) schedule()
    }
  }

  /**
   * 发送单个上传任务：算 MD5 建/续直传授权后 PUT 到对象存储，再通知服务端确认；
   * 后端无直传能力（本地开发）时自动退化为旧 multipart 通道。
   * @param {Object} row 上传任务行（响应式对象）
   * @returns {Promise<void>}
   */
  async function send(row) {
    if (row.busy || disposed) return
    row.busy = true
    row.failureMessage = ''
    try {
      const file = files.get(row.key)
      if (!file) throw new Error('请重新选择图片')
      row.status = 'PREPARING'
      if (!row.payload) row.payload = {
        requestId: row.key, originalName: file.name, fileSize: file.size,
        contentType: file.type || (/\.png$/i.test(file.name) ? 'image/png' : 'image/jpeg'),
        contentMd5: await checksum(file),
      }
      if (disposed) return
      let grant
      try {
        const response = row.id
          ? await photoApi.authorizeUpload(collectionId, row.id)
          : await photoApi.prepareUpload(collectionId, row.payload)
        grant = response.data
      } catch (error) {
        // Only an explicitly configured local development backend uses the old transport.
        if (error.response?.data?.code !== 'DIRECT_UPLOAD_UNAVAILABLE') throw error
        row.status = 'UPLOADING'
        await photoApi.upload(collectionId, [file], event => {
          if (event.total) row.progress = Math.round(event.loaded / event.total * 100)
          if (row.progress === 100) row.status = 'CONFIRMING'
        })
        row.status = 'SUCCESS'
        files.delete(row.key)
        await onCompleted()
        return
      }
      row.id = grant.job.id
      if (grant.job.status !== 'UPLOADING') {
        Object.assign(row, grant.job)
        if (grant.job.status === 'SUCCESS') await onCompleted()
        return
      }
      row.status = 'UPLOADING'
      row.progress = 0
      await transfer(grant, file, value => { row.progress = value }, controllers)
      row.progress = 100
      row.status = 'CONFIRMING'
      const { data } = await photoApi.completeUpload(collectionId, row.id)
      Object.assign(row, data)
      files.delete(row.key)
    } catch (error) {
      row.status = 'TRANSFER_FAILED'
      row.failureMessage = error.response ? apiErrorMessage(error, '上传未完成，请重试') : error.message
    } finally {
      row.busy = false
      schedule()
    }
  }

  /**
   * 批量加入待上传文件：为每个文件建任务行并以双并发依次发送。
   * @param {File[]} selected 用户选择或拖放的图片文件
   * @returns {Promise<void>} 全部发送流程结束后 resolve（单文件失败只标记该行）
   */
  async function addFiles(selected) {
    const rows = selected.map(file => {
      const key = crypto.randomUUID()
      files.set(key, file)
      return { key, originalName: file.name, fileSize: file.size, status: 'PREPARING', progress: 0 }
    })
    uploads.value.push(...rows)
    // Always pass Vue's reactive proxies to the asynchronous transfer.
    const added = rows.map(row => uploads.value.find(item => item.key === row.key))
    let next = 0
    const run = async () => { while (next < added.length && !disposed) await send(added[next++]) }
    await Promise.all([run(), run()])
  }

  /**
   * 重试上传任务：传输中断且本地还有文件时先向服务端确认是否已落盘，避免重复传字节；
   * 处理失败则走服务端重跑处理。
   * @param {Object} row 上传任务行
   * @returns {Promise<void>}
   */
  async function retry(row) {
    if (row.busy) return
    if (row.status === 'TRANSFER_FAILED' && files.has(row.key)) {
      // A lost acknowledgement may hide a successful PUT. Confirm before sending the bytes again.
      if (row.id) {
        try {
          const { data } = await photoApi.completeUpload(collectionId, row.id)
          Object.assign(row, data)
          files.delete(row.key)
          if (data.status === 'SUCCESS') await onCompleted()
          return
        } catch (error) {
          if (error.response?.data?.code !== 'UPLOAD_NOT_RECEIVED') {
            row.failureMessage = apiErrorMessage(error, '暂时无法确认上传状态，请稍后重试')
            return
          }
        }
      }
      return send(row)
    }
    row.busy = true
    try {
      const { data } = row.status === 'FAILED'
        ? await photoApi.retryUpload(collectionId, row.id)
        : await photoApi.completeUpload(collectionId, row.id)
      Object.assign(row, data)
      if (data.status === 'SUCCESS') await onCompleted()
    } catch (error) {
      row.failureMessage = error.response?.data?.code === 'UPLOAD_NOT_RECEIVED'
        ? '图片尚未上传完成，请移除此任务后重新选择图片'
        : apiErrorMessage(error, '重试失败，请稍后再试')
    } finally { row.busy = false; schedule() }
  }

  /**
   * 移除上传任务：未完成任务先通知服务端取消，再从列表与本地文件缓存中删除。
   * @param {Object} row 上传任务行
   * @returns {Promise<void>}
   */
  async function dismiss(row) {
    if (row.busy) return
    row.busy = true
    try {
      if (row.id && row.status !== 'SUCCESS') await photoApi.cancelUpload(collectionId, row.id)
      uploads.value = uploads.value.filter(item => item.key !== row.key)
      files.delete(row.key)
    } catch (error) { row.failureMessage = apiErrorMessage(error, '移除任务失败') }
    finally { row.busy = false }
  }

  /**
   * 页面关闭/刷新拦截：仍有图片在传输时弹浏览器确认，避免误关中断上传。
   * @param {Event} event beforeunload 事件
   */
  const beforeUnload = event => {
    if (transferring.value) { event.preventDefault(); event.returnValue = '' }
  }
  window.addEventListener('beforeunload', beforeUnload)
  onBeforeUnmount(() => {
    disposed = true
    window.removeEventListener('beforeunload', beforeUnload)
    clearTimeout(timer)
    for (const request of controllers) request.abort()
  })
  return { uploads, uploading, transferring, syncError, uploadLabel, addFiles, refreshUploads, retry, dismiss }
}
