import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useAuthStore = defineStore('auth', () => {
  const user = ref(null)
  const expired = ref(false)
  let token = null
  let expiresAt = 0
  let timer

  // Retain unsent text across reauthentication only for the same account.
  const drafts = new Map()
  let draftOwner

  function clearSession() {
    clearTimeout(timer)
    token = null
    expiresAt = 0
    user.value = null
    expired.value = false
  }

  function logout() {
    clearSession()
    drafts.clear()
  }

  // A delayed 401 from an older request must not clear a newer login.
  function expire(authorization) {
    if (token && authorization === 'Bearer ' + token) {
      clearSession()
      expired.value = true
    }
  }

  function currentToken() {
    if (token && Date.now() >= expiresAt) expire('Bearer ' + token)
    return token
  }

  function startSession({ accessToken, tokenType, expiresIn, user: profile }) {
    if (!accessToken || tokenType !== 'Bearer' || !profile ||
        !Number.isFinite(expiresIn) || expiresIn <= 0) throw new Error('Invalid login response')
    clearSession()
    if (draftOwner !== profile.userId) drafts.clear()
    draftOwner = profile.userId
    user.value = profile
    token = accessToken
    expiresAt = Date.now() + expiresIn * 1000
    timer = setTimeout(() => expire('Bearer ' + accessToken), expiresIn * 1000)
  }

  return { user, expired, currentToken, startSession, logout, expire,
    getDraft: key => drafts.get(key),
    saveDraft: (key, text) => drafts.set(key, text),
    discardDraft: key => drafts.delete(key),
  }
})
