<script setup>
defineProps({ kind: { type: String, required: true }, message: String })
</script>

<template>
  <div v-if="message" class="feedback" :class="kind" :role="kind === 'error' ? 'alert' : 'status'">
    <span v-if="kind === 'loading'" class="spinner" aria-hidden="true"></span>
    {{ message }}
    <slot />
  </div>
</template>
