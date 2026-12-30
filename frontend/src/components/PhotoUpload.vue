<script setup lang="ts">
import { ref } from 'vue'
import { Camera, X, LoaderCircle } from 'lucide-vue-next'
import { uploadAttachment } from '../services/attachments'
import { errorMessage } from '../services/errors'

const props = withDefaults(defineProps<{ label?: string; max?: number }>(), { label: '照片', max: 3 })
const ids = defineModel<number[]>({ default: () => [] })
const previews = ref<{ id: number; url: string }[]>([])
const busy = ref(false)
const error = ref('')
const input = ref<HTMLInputElement>()

async function onPick(e: Event) {
  const files = Array.from((e.target as HTMLInputElement).files || [])
  ;(e.target as HTMLInputElement).value = ''
  error.value = ''
  for (const f of files) {
    if (ids.value.length >= props.max) { error.value = `最多上传 ${props.max} 张`; break }
    if (!['image/jpeg', 'image/png'].includes(f.type)) { error.value = '只支持 JPG / PNG'; continue }
    if (f.size > 5 * 1024 * 1024) { error.value = '单张不超过 5 MB'; continue }
    busy.value = true
    try {
      const r = await uploadAttachment(f)
      ids.value = [...ids.value, r.id]
      previews.value.push({ id: r.id, url: URL.createObjectURL(f) })
    } catch (err) {
      error.value = errorMessage(err, '上传失败，可重试')
    } finally { busy.value = false }
  }
}
function remove(id: number) {
  ids.value = ids.value.filter((x) => x !== id)
  previews.value = previews.value.filter((p) => p.id !== id)
}
</script>

<template>
  <div class="field">
    <label>{{ label }}（JPG/PNG，单张 ≤5MB，最多 {{ max }} 张）</label>
    <div class="photos">
      <div v-for="p in previews" :key="p.id" class="photo">
        <img :src="p.url" alt="已上传照片" />
        <button type="button" aria-label="移除" @click="remove(p.id)"><X :size="13" /></button>
      </div>
      <button v-if="ids.length < max" type="button" class="photo-add" :disabled="busy" @click="input?.click()">
        <LoaderCircle v-if="busy" :size="20" class="spin" />
        <Camera v-else :size="20" />
        {{ busy ? '上传中' : '添加照片' }}
      </button>
    </div>
    <input ref="input" type="file" accept="image/jpeg,image/png" multiple hidden @change="onPick" />
    <span v-if="error" class="err">{{ error }}</span>
  </div>
</template>
