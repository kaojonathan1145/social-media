<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { deletePost } from '../api'
import { useAuthStore } from '../stores/auth'
import { formatTime, initial } from '../utils/format'
import { errorMessage, useFeedback } from '../utils/feedback'
import StateMessage from './StateMessage.vue'
import CommentList from './CommentList.vue'
import ConfirmDialog from './ConfirmDialog.vue'
import PostEditForm from './PostEditForm.vue'

const props = defineProps({ post: { type: Object, required: true } })
const emit = defineEmits(['updated', 'deleted'])
const auth = useAuthStore()
const owner = computed(() => auth.user?.userId === props.post.userId)
const editing = ref(false)
const editButton = ref(null)
const confirming = ref(false)
const deleting = ref(false)
const error = ref('')
const { message, show } = useFeedback()

watch(owner, () => {
  editing.value = false
  confirming.value = false
})

async function finishEdit(content) {
  editing.value = false
  if (content !== undefined) {
    emit('updated', props.post.postId, content)
    show('文章已更新。')
  }
  await nextTick()
  editButton.value?.focus()
}

async function remove() {
  if (deleting.value || !owner.value || !auth.currentToken()) return
  deleting.value = true
  error.value = ''
  try {
    await deletePost(props.post.postId)
    confirming.value = false
    auth.discardDraft('reply-' + props.post.postId)
    auth.discardDraft('edit-' + props.post.postId)
    emit('deleted', props.post.postId)
  } catch (reason) {
    error.value = errorMessage(reason)
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <article class="card post">
    <div class="author">
      <span class="avatar" aria-hidden="true">{{ initial(post.username) }}</span>
      <div>
        <h3>{{ post.username }}</h3>
        <time :datetime="post.createdAt">{{ formatTime(post.createdAt) }}</time>
      </div>
      <div v-if="owner && !editing" class="owner-tools">
        <button ref="editButton" @click="editing = true">編輯</button>
        <button class="remove" @click="error = ''; confirming = true">刪除</button>
      </div>
    </div>
    <PostEditForm v-if="owner && editing" :post="post" @cancel="finishEdit()" @saved="finishEdit" />
    <p v-else class="plain">{{ post.content }}</p>
    <StateMessage v-if="!editing" kind="success" :message="message" />
    <CommentList :post-id="post.postId" />
    <ConfirmDialog v-if="owner && confirming" :busy="deleting" :error="error"
                   @confirm="remove" @cancel="confirming = false" />
  </article>
</template>
