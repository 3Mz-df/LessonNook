<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue';
import { creatorPreviewVideoURL, openPlaybackSession } from '@/service/api/learning';

defineOptions({ name: 'CourseOwnerPreview' });

const props = defineProps<{ courseId: number; lessonId: number; title: string }>();
const emit = defineEmits<{ close: [] }>();
const loading = ref(false);
const ready = ref(false);
const error = ref('');
let active = true;

function updateVisible(show: boolean) {
  if (!show) emit('close');
}

async function openVideo() {
  if (loading.value) return;
  loading.value = true;
  ready.value = false;
  error.value = '';
  const result = await openPlaybackSession();
  if (!active) return;
  loading.value = false;
  if (result.error !== null) error.value = result.error;
  else ready.value = true;
}

function onVideoError() {
  error.value = '视频暂时无法播放，请重试';
  ready.value = false;
}

onMounted(openVideo);
onBeforeUnmount(() => {
  active = false;
});
</script>

<template>
  <NModal :show="true" preset="card" title="私下预览" class="w-720px max-w-95vw" @update:show="updateVisible">
    <p class="mb-8px break-words text-16px font-650">{{ title }}</p>
    <p class="mb-12px text-13px" style="color: var(--eams-muted)">仅课程作者可查看，不记录学习进度。</p>
    <p v-if="loading" role="status">正在打开视频…</p>
    <NAlert v-else-if="error" type="warning">
      {{ error }}
      <NButton text type="primary" @click="openVideo">重试</NButton>
    </NAlert>
    <video
      v-else-if="ready"
      class="block w-full rounded-8px bg-black"
      :src="creatorPreviewVideoURL(props.courseId, props.lessonId)"
      :aria-label="title"
      controls
      playsinline
      preload="metadata"
      @error="onVideoError"
    ></video>
  </NModal>
</template>
