<script setup>
import ContentForm from './ContentForm.vue'
import { createPost } from '../api'
defineEmits(['created'])
</script>

<template>
  <section class="card composer" aria-label="新增文章">
    <ContentForm draft-key="new-post" label="今天想分享什麼？" action="發布文章"
                 :submit="createPost" @saved="$emit('created', $event)" />
  </section>
</template>
