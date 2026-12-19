<script setup>
import { onMounted, ref } from 'vue'
import StateMessage from './StateMessage.vue'

const props = defineProps({ busy: Boolean, error: String })
const emit = defineEmits(['confirm', 'cancel'])
const dialog = ref(null)
onMounted(() => dialog.value.showModal())

function cancel() {
  if (props.busy) return
  dialog.value.close()
  emit('cancel')
}
</script>

<template>
  <dialog ref="dialog" class="card confirm" aria-labelledby="confirm-title" aria-describedby="confirm-detail"
          @cancel.prevent="cancel">
    <h2 id="confirm-title">刪除這篇文章？</h2>
    <p id="confirm-detail">文章和所有留言都會一併刪除，無法復原。</p>
    <StateMessage kind="error" :message="error" />
    <div class="form-actions">
      <button class="secondary" autofocus :disabled="busy" @click="cancel">取消</button>
      <button class="primary danger" :disabled="busy" @click="$emit('confirm')">
        {{ busy ? '刪除中…' : '確認刪除' }}
      </button>
    </div>
  </dialog>
</template>
