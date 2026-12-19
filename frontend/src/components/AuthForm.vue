<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login, register } from '../api'
import { useAuthStore } from '../stores/auth'
import { errorMessage } from '../utils/feedback'

const props = defineProps({ registering: Boolean })
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const username = ref('')
const phoneNumber = ref('')
const email = ref('')
const password = ref('')
const busy = ref(false)
const error = ref('')

async function submit() {
  if (busy.value) return
  error.value = ''
  if (!password.value.trim() || new TextEncoder().encode(password.value).length > 72) {
    error.value = '密碼不可空白，且不可超過 72 個 UTF-8 位元組。'
    return
  }
  busy.value = true
  const credentials = { phoneNumber: phoneNumber.value, password: password.value }
  try {
    if (props.registering) {
      await register({ ...credentials, username: username.value, email: email.value })
      await router.replace({ path: '/login', query: { registered: '1' } })
    } else {
      auth.startSession(await login(credentials))
      await router.replace('/')
    }
  } catch ({ status }) {
    error.value = ({
      400: '請檢查各欄位的格式與長度。',
      401: '手機號碼或密碼不正確。',
      409: '手機號碼或電子郵件已註冊。',
    })[status] || errorMessage({ status })
  } finally {
    password.value = ''
    busy.value = false
  }
}
</script>

<template>
  <section class="auth card">
    <div class="cover" aria-hidden="true"></div>
    <form @submit.prevent="submit">
      <h1>{{ registering ? '加入日和' : '歡迎回來' }}</h1>
      <p v-if="!registering && route.query.registered === '1'" class="notice" role="status">
        註冊成功，請使用手機號碼登入。
      </p>
      <label v-if="registering">使用者名稱
        <input v-model.trim="username" autocomplete="nickname" maxlength="50" required />
      </label>
      <label>手機號碼
        <input v-model.trim="phoneNumber" type="tel" autocomplete="tel" maxlength="20"
               pattern="[+]?[0-9]+" title="請輸入數字，可在開頭加上 +" required />
      </label>
      <label v-if="registering">電子郵件
        <input v-model.trim="email" type="email" autocomplete="email" maxlength="254" required />
      </label>
      <label>密碼
        <input v-model="password" type="password" maxlength="72" required
               :autocomplete="registering ? 'new-password' : 'current-password'" />
      </label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button class="primary" :disabled="busy">{{ busy ? '處理中…' : registering ? '建立帳號' : '登入' }}</button>
      <p v-if="registering">已經有帳號？ <RouterLink to="/login">登入</RouterLink></p>
      <p v-else>還沒有帳號？ <RouterLink to="/register">立即註冊</RouterLink></p>
    </form>
  </section>
</template>
