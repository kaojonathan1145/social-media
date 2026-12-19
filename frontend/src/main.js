import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import './assets/main.css'

const app = createApp(App)
app.use(createPinia())
const auth = useAuthStore()
document.addEventListener('visibilitychange', () => {
  if (!document.hidden) auth.currentToken()
})
app.use(router).mount('#app')
