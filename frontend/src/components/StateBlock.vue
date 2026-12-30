<script setup lang="ts">
defineProps<{ kind: 'loading' | 'empty' | 'error'; title?: string; desc?: string }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <div v-if="kind === 'loading'" class="skeleton" aria-label="加载中">
    <div style="width: 38%" /><div style="width: 72%" /><div style="width: 55%" /><div style="width: 64%" />
  </div>
  <div v-else class="state" :class="{ error: kind === 'error' }">
    <div class="t">{{ title || (kind === 'error' ? '加载失败' : '暂无数据') }}</div>
    <div v-if="desc" class="d">{{ desc }}</div>
    <button v-if="kind === 'error'" class="btn sm" @click="$emit('retry')">重试</button>
  </div>
</template>
