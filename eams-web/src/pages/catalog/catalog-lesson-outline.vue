<script setup lang="ts">
import { computed, ref, shallowRef, useId, watch } from 'vue';
import { catalogPreviewURL, fetchCatalogLessons } from '@/service/api/catalog';
import type { CatalogLesson } from '@/service/api/catalog';

defineOptions({ name: 'CatalogLessonOutline' });

const props = defineProps<{ courseId: number; preloaded?: CatalogLesson[] }>();
const emit = defineEmits<{ reload: [] }>();
const panelId = useId();
const expanded = ref(props.preloaded !== undefined);
const loading = ref(false);
const loadError = ref('');
const videoError = ref(false);
const retryCount = ref(0);
const fetchedLessons = shallowRef<CatalogLesson[]>([]);
const lessons = computed(() => props.preloaded ?? fetchedLessons.value);
const selectedLesson = shallowRef<CatalogLesson | null>(null);

watch([expanded, retryCount], async ([open], _previous, onCleanup) => {
  selectedLesson.value = null;
  if (!open || props.preloaded !== undefined) return;

  // 只在用户展开时查课节，离开或收起时取消旧请求。
  const request = new AbortController();
  onCleanup(() => request.abort());
  loading.value = true;
  loadError.value = '';
  const result = await fetchCatalogLessons(props.courseId, request.signal);
  if (request.signal.aborted) return;
  if (result.error === null) fetchedLessons.value = result.data;
  else loadError.value = result.error;
  loading.value = false;
});

function reloadLessons() {
  if (props.preloaded !== undefined) emit('reload');
  else retryCount.value += 1;
}

function preview(lesson: CatalogLesson) {
  if (!lesson.previewAvailable) return;
  videoError.value = false;
  selectedLesson.value = lesson;
}
</script>

<template>
  <section class="catalog-outline">
    <NButton
      v-if="preloaded === undefined"
      text
      type="primary"
      :aria-expanded="expanded"
      :aria-controls="panelId"
      @click="expanded = !expanded"
    >
      {{ expanded ? '收起课节' : '查看课节与试看' }}
    </NButton>
    <div v-show="expanded" :id="panelId" class="outline-panel" :aria-busy="loading">
      <p v-if="loading" class="outline-note" role="status">正在加载课节…</p>
      <div v-else-if="loadError" class="outline-note" role="alert">
        {{ loadError }}
        <NButton text type="primary" @click="reloadLessons">重试</NButton>
      </div>
      <p v-else-if="!lessons.length" class="outline-note">暂无课节</p>
      <ol v-else class="outline-list">
        <li v-for="(lesson, index) in lessons" :key="lesson.id" class="outline-item">
          <span class="outline-title">
            <span class="outline-number">{{ String(index + 1).padStart(2, '0') }}</span>
            {{ lesson.title }}
          </span>
          <NButton
            v-if="lesson.previewAvailable"
            size="small"
            secondary
            type="primary"
            :aria-label="`试看：${lesson.title}`"
            @click="preview(lesson)"
          >
            试看
          </NButton>
          <span v-else class="outline-note">未开放试看</span>
        </li>
      </ol>
      <div v-if="expanded && selectedLesson" class="outline-player">
        <div class="outline-player-heading">
          <h4>试看 · {{ selectedLesson.title }}</h4>
          <NButton text type="primary" @click="selectedLesson = null">关闭试看</NButton>
        </div>
        <div v-if="videoError" class="outline-note" role="alert">
          当前视频不可试看。
          <NButton text type="primary" @click="reloadLessons">刷新课节</NButton>
        </div>
        <video
          v-else
          :key="selectedLesson.id"
          :src="catalogPreviewURL(courseId, selectedLesson.id)"
          :aria-label="`试看：${selectedLesson.title}`"
          controls
          playsinline
          preload="metadata"
          @error="videoError = true"
        ></video>
      </div>
    </div>
  </section>
</template>

<style scoped>
.catalog-outline {
  flex-basis: 100%;
  min-width: 0;
}

.outline-panel {
  margin-top: 12px;
  padding: 12px;
  border: 1px solid var(--catalog-line);
  border-radius: 8px;
}

.outline-list {
  display: grid;
  gap: 4px;
}

.outline-item,
.outline-player-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.outline-item {
  min-height: 38px;
  padding: 4px 6px;
}

.outline-title {
  min-width: 0;
  overflow-wrap: anywhere;
}

.outline-number,
.outline-note {
  color: var(--catalog-muted);
  font-size: 13px;
}

.outline-number {
  margin-inline-end: 5px;
  font-variant-numeric: tabular-nums;
}

.outline-item .outline-note {
  flex-shrink: 0;
}

.outline-player {
  width: min(100%, 740px);
  margin-top: 12px;
}

.outline-player-heading {
  margin-bottom: 8px;
}

.outline-player-heading h4 {
  font-weight: 650;
  overflow-wrap: anywhere;
}

.outline-player-heading button {
  flex-shrink: 0;
}

.outline-player video {
  display: block;
  width: 100%;
  aspect-ratio: 16 / 9;
  border-radius: 8px;
  background: #090d0b;
}
</style>
