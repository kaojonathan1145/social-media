<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { getPosts, getPost } from '../api'
import { useAuthStore } from '../stores/auth'
import { useFeedback, useList } from '../utils/feedback'
import PostComposer from '../components/PostComposer.vue'
import PostCard from '../components/PostCard.vue'
import StateMessage from '../components/StateMessage.vue'

const auth = useAuthStore()
const feedTitle = ref(null)
const { items: posts, loading, error, load } = useList(getPosts)
const { message, kind, show } = useFeedback()

function created() {
  show('文章已發布。')
  load()
}

async function updated(id, content) {
  const previous = posts.value.find(post => post.postId === id)
  if (!previous) return load()
  previous.content = content
  try {
    const fresh = await getPost(id)
    const index = posts.value.indexOf(previous)
    if (loading.value) load()
    else if (index !== -1 && previous.content === content) posts.value[index] = fresh
  } catch {
    show('已儲存變更，正在重新載入動態。')
    load()
  }
}

async function deleted(id) {
  posts.value = posts.value.filter(post => post.postId !== id)
  show('已刪除文章與留言。')
  load()
  await nextTick()
  feedTitle.value.focus()
}
onMounted(load)
</script>

<template>
  <section class="hero">
    <span class="eyebrow">HIYORI COMMUNITY</span>
    <h1>日常裡的好風景</h1>
    <p>來看看大家今天分享了什麼。</p>
  </section>
  <div class="columns">
    <section aria-labelledby="feed-title">
      <div class="feed-heading">
        <h2 id="feed-title" ref="feedTitle" tabindex="-1">最新動態</h2>
        <button class="refresh" :disabled="loading" @click="load">
          <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M20 10a8 8 0 1 0-1 7M20 4v6h-6"/>
          </svg>重新整理
        </button>
      </div>
      <PostComposer v-if="auth.user" @created="created" />
      <StateMessage :kind="kind" :message="message" />
      <StateMessage v-if="loading" kind="loading" message="正在載入動態…" />
      <StateMessage v-else-if="error" kind="error" :message="error">
        <button class="link" @click="load">再試一次</button>
      </StateMessage>
      <StateMessage v-else-if="!posts.length" class="card state" kind="empty" message="目前還沒有文章。" />
      <PostCard v-for="post in posts" :key="post.postId" :post="post" @updated="updated" @deleted="deleted" />
    </section>
    <aside class="card">
      <svg width="142" height="70" viewBox="0 0 142 70" aria-hidden="true">
        <path d="M2 56C29 40 51 44 46 58S12 51 78 33" stroke="#579990" stroke-dasharray="4 4" fill="none"/>
        <path d="M67 25 135 4 112 54 96 37 84 47 85 32Z" fill="#a9ddd1" stroke="#176762" stroke-linejoin="round" stroke-width="2"/>
        <path d="M85 32 135 4 96 37 84 47Z" fill="#fff" stroke="#176762" stroke-linejoin="round" stroke-width="2"/>
        <circle cx="54" cy="15" r="5" fill="#ffb85e"/>
      </svg>
      <template v-if="auth.user">
        <h2>嗨，{{ auth.user.username }}</h2>
        <p>歡迎回到日和，看看社群的新鮮事。</p>
      </template>
      <template v-else>
        <h2>加入日和</h2>
        <p>從一張風景、一頓晚餐開始，和大家分享生活中的小事。</p>
        <RouterLink class="primary" to="/register">建立帳號</RouterLink>
        <small>已有帳號？ <RouterLink to="/login">登入</RouterLink></small>
      </template>
    </aside>
  </div>
</template>
