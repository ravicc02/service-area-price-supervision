<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { attachmentObjectUrl } from '../services/attachments'
const props = defineProps<{ id: number }>()
const url = ref('')
const failed = ref(false)
onMounted(async () => {
  try { url.value = await attachmentObjectUrl(props.id) } catch { failed.value = true }
})
onBeforeUnmount(() => { if (url.value) URL.revokeObjectURL(url.value) })
</script>

<template>
  <a v-if="url" :href="url" target="_blank" rel="noopener" class="photo" style="display:block">
    <img :src="url" alt="凭证照片" />
  </a>
  <div v-else class="photo" style="display:grid;place-items:center;color:var(--muted);font-size:12px">
    {{ failed ? '加载失败' : '加载中…' }}
  </div>
</template>
