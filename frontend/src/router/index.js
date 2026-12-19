import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import HomeView from '../views/HomeView.vue'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: () => ({ top: 0 }),
  routes: [
    { path: '/', component: HomeView, meta: { title: '最新動態' } },
    { path: '/login', component: () => import('../views/LoginView.vue'), meta: { title: '登入' } },
    { path: '/register', component: () => import('../views/RegisterView.vue'), meta: { title: '註冊' } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach(to => {
  if (to.path !== '/' && useAuthStore().currentToken()) return '/'
})
router.afterEach(to => { document.title = to.meta.title + ' · 日和社群' })

export default router
