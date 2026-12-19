<script setup>
import ContentForm from './ContentForm.vue'
import { createComment } from '../api'
defineProps({ postId: { type: Number, required: true } })
defineEmits(['created'])
</script>

<template>
  <ContentForm :draft-key="'reply-' + postId" :limit="1000" label="寫下留言…" action="送出留言"
               :submit="content => createComment(postId, content)" @saved="$emit('created')" />
</template>
