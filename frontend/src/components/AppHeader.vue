<script setup>
import { useAuthStore } from '../stores/auth'
import { initial } from '../utils/format'
import sun from '../assets/sun.svg'
const auth = useAuthStore()
</script>

<template>
  <header class="topbar">
    <nav class="wrap" aria-label="主要導覽">
      <RouterLink class="brand" to="/"><img :src="sun" alt="" />日和</RouterLink>
      <RouterLink class="home-link" to="/">社群動態</RouterLink>
      <div v-if="auth.user" class="actions">
        <span class="avatar">{{ initial(auth.user.username) }}</span>
        <strong class="username">{{ auth.user.username }}</strong>
        <button class="link" @click="auth.logout()">登出</button>
      </div>
      <div v-else class="actions">
        <RouterLink class="link" to="/login">登入</RouterLink>
        <RouterLink class="primary" to="/register">註冊</RouterLink>
      </div>
    </nav>
  </header>
</template>
