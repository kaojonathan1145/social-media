<script setup>
import ContentForm from './ContentForm.vue'
import { updatePost } from '../api'
const props = defineProps({ post: { type: Object, required: true } })
defineEmits(['saved', 'cancel'])

function save(content) {
  return updatePost(props.post.postId, content, props.post.image ?? null)
}
</script>

<template>
  <ContentForm editing :draft-key="'edit-' + post.postId" label="編輯文章內容" action="儲存變更"
               :initial="post.content" :submit="save" @saved="(_, content) => $emit('saved', content)"
               @cancel="$emit('cancel')" />
</template>
