<script setup>
import { ref } from 'vue'
import { getComments } from '../api'
import { useAuthStore } from '../stores/auth'
import { formatTime, initial } from '../utils/format'
import { useFeedback, useList } from '../utils/feedback'
import CommentForm from './CommentForm.vue'
import StateMessage from './StateMessage.vue'

const props = defineProps({ postId: { type: Number, required: true } })
const auth = useAuthStore()
const open = ref(false)
const visited = ref(false)
const { items, loading, error, load } = useList(() => getComments(props.postId))
const { message, show } = useFeedback()

function toggle() {
  visited.value = true
  open.value = !open.value
  if (open.value && !loading.value) load()
}

function submitted() {
  show('留言已送出。')
  load()
}
</script>

<template>
  <section class="thread">
    <button class="toggle" :aria-expanded="open" :aria-controls="'thread-' + postId" @click="toggle">
      <svg width="18" height="18" viewBox="0 0 24 24" stroke="currentColor" fill="none"
           stroke-width="1.8" stroke-linejoin="round" aria-hidden="true">
        <path d="M21 11a9 8 0 0 1-12 7.6L3 21l1.6-5.5A9 8 0 1 1 21 11Z"/>
      </svg>
      {{ open ? '收合留言' : '查看留言' }}
    </button>
    <div v-show="open" :id="'thread-' + postId">
      <StateMessage kind="success" :message="message" />
      <StateMessage v-if="loading" kind="loading" message="正在載入留言…" />
      <StateMessage v-else-if="error" kind="error" :message="error">
        <button class="link" @click="load">重試</button>
      </StateMessage>
      <StateMessage v-else-if="!items.length" kind="empty" message="還沒有人留言。" />
      <ul v-if="items.length">
        <li v-for="comment in items" :key="comment.commentId">
          <span class="avatar" aria-hidden="true">{{ initial(comment.username) }}</span>
          <div>
            <strong>{{ comment.username }}</strong>
            <time :datetime="comment.createdAt">{{ formatTime(comment.createdAt) }}</time>
            <p class="plain">{{ comment.content }}</p>
          </div>
        </li>
      </ul>
      <CommentForm v-if="visited && auth.user" :post-id="postId" @created="submitted" />
      <div v-else-if="!auth.user" class="login-hint"><RouterLink to="/login">登入</RouterLink> 後即可留言。</div>
    </div>
  </section>
</template>
