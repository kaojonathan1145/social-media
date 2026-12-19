<script setup>
import AppHeader from './components/AppHeader.vue'
import { useAuthStore } from './stores/auth'

const auth = useAuthStore()
</script>

<template>
  <AppHeader />
  <main class="wrap">
    <p v-if="auth.expired" class="notice" role="status">
      登入已逾時，請 <RouterLink to="/login">重新登入</RouterLink>。
    </p>
    <RouterView />
  </main>
</template>
