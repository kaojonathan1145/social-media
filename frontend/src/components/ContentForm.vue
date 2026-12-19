<script setup>
import { computed, onMounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth'
import { errorMessage } from '../utils/feedback'
import StateMessage from './StateMessage.vue'

const props = defineProps({
  draftKey: { type: String, required: true },
  submit: { type: Function, required: true },
  label: { type: String, required: true },
  action: { type: String, required: true },
  limit: { type: Number, default: 10_000 },
  initial: { type: String, default: '' },
  editing: Boolean,
})
const emit = defineEmits(['saved', 'cancel'])
const auth = useAuthStore()
const field = ref(null)
const content = ref(auth.getDraft(props.draftKey) ?? props.initial)
const tooLong = computed(() => content.value.length > props.limit)
const lengthError = computed(() => tooLong.value
  ? `內容最多 ${props.limit.toLocaleString('zh-TW')} 個 UTF-16 單位，請刪減 ${content.value.length - props.limit} 個單位。`
  : '')
const busy = ref(false)
const error = ref('')

onMounted(() => {
  if (props.editing) field.value.focus()
})

function onInput(event) {
  error.value = ''
  auth.saveDraft(props.draftKey, event.target.value)
}

function cancel() {
  if (!props.editing || busy.value) return
  auth.discardDraft(props.draftKey)
  emit('cancel')
}

async function save() {
  if (busy.value || !auth.currentToken()) return
  if (!content.value.trim() || tooLong.value) {
    error.value = tooLong.value ? '' : '內容不可空白。'
    field.value.focus()
    return
  }
  busy.value = true
  error.value = ''
  try {
    const result = await props.submit(content.value)
    auth.discardDraft(props.draftKey)
    emit('saved', result, content.value)
    content.value = ''
  } catch (reason) {
    error.value = errorMessage(reason)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="content-form" :aria-busy="busy" @submit.prevent="save">
    <textarea ref="field" v-model="content" :aria-label="label" :placeholder="label"
              :rows="editing ? 4 : 2" :aria-invalid="tooLong" :aria-describedby="'count-' + draftKey"
              :readonly="busy" required
              @input="onInput" @keydown.esc="cancel"></textarea>
    <StateMessage kind="error" :message="lengthError || error" />
    <div class="form-actions">
      <small :id="'count-' + draftKey" title="以 UTF-16 單位計算">{{ content.length }} / {{ limit }}</small>
      <button v-if="editing" type="button" class="link" :disabled="busy" @click="cancel">取消</button>
      <button class="primary" :disabled="busy || tooLong">{{ busy ? '送出中…' : action }}</button>
    </div>
  </form>
</template>
