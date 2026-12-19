import { ref, onUnmounted } from 'vue'

export function errorMessage({ status }) {
  return ({
    400: '請檢查內容是否空白或超過長度限制。',
    401: '登入已逾時，請重新登入。',
    403: '你沒有權限進行這項操作。',
    404: '找不到這篇文章，可能已被刪除。',
    409: '資料已變更，請重新整理後再試。',
    413: '送出的資料超過 256 KB，請縮短內容後再試。',
    429: '操作過於頻繁，請稍候再試。',
    500: '伺服器暫時無法處理，請稍後再試。',
  })[status] || '無法確認最新狀態，請檢查連線並重新整理。'
}

export function useFeedback() {
  const message = ref('')
  const kind = ref('success')
  let timer

  function show(text, type = 'success') {
    clearTimeout(timer)
    message.value = text
    kind.value = type
    if (type === 'success') timer = setTimeout(() => { message.value = '' }, 4000)
  }

  onUnmounted(() => clearTimeout(timer))
  return { message, kind, show }
}

export function useList(fetchList) {
  const items = ref([])
  const loading = ref(false)
  const error = ref('')
  let version = 0

  async function load() {
    const request = ++version
    loading.value = true
    error.value = ''
    try {
      const rows = await fetchList()
      if (version === request) items.value = rows
    } catch (reason) {
      if (version === request) error.value = errorMessage(reason)
    } finally {
      if (version === request) loading.value = false
    }
  }

  return { items, loading, error, load }
}
