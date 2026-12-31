<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useTemplateRef } from 'vue';
import { useIntervalFn } from '@vueuse/core';
import { formatPlaybackTime } from '@/utils/eams';
import { localStg } from '@/utils/storage';
import { learningVideoURL, openPlaybackSession, saveLessonProgress } from '@/service/api/learning';
import type { LearningLesson, LessonProgress } from '@/service/api/learning';
import { useAuthStore } from '@/store/modules/auth';

defineOptions({ name: 'LearningPlayer' });

const props = defineProps<{ courseId: number; lesson: LearningLesson }>();
const emit = defineEmits<{ saved: [lessonId: number, progress: LessonProgress] }>();

const player = useTemplateRef<HTMLVideoElement>('player');
const authStore = useAuthStore();
const lessonId = props.lesson.id;
const courseId = props.courseId;
const ownerToken = authStore.token;
const videoURL = learningVideoURL(courseId, lessonId);
const currentSeconds = ref(props.lesson.positionSeconds);
const completed = ref(props.lesson.completed);
const resumedAt = ref(0);
const opening = ref(false);
const hasSession = ref(false);
const videoError = ref('');
const saveError = ref(false);
const resumeLabel = computed(() =>
  resumedAt.value ? `已定位到上次观看的 ${formatPlaybackTime(resumedAt.value)}` : ''
);
let active = true;
let restoring = false;
let hasActivity = false;
let lastSaved: LessonProgress | null = null;
let saveQueue = Promise.resolve();

function isCurrentAccount() {
  return Boolean(ownerToken) && localStg.get('token') === ownerToken;
}

async function openVideo() {
  if (opening.value || !isCurrentAccount()) return;
  opening.value = true;
  hasSession.value = false;
  videoError.value = '';
  restoring = false;
  const result = await openPlaybackSession();
  if (!active) return;
  opening.value = false;
  if (result.error !== null) {
    videoError.value = result.error;
    return;
  }
  hasSession.value = true;
}

function restorePosition() {
  const video = player.value;
  if (!video || !Number.isFinite(video.duration) || currentSeconds.value <= 0) return;
  // 已看到结尾的课节再次打开时，从头播放；其他课节自动定位到保存的位置。
  if (completed.value && currentSeconds.value >= Math.floor(video.duration)) return;
  const position = Math.min(currentSeconds.value, Math.max(0, video.duration - 0.25));
  if (position === 0) return;
  restoring = true;
  resumedAt.value = Math.floor(position);
  video.currentTime = position;
}

function updatePosition() {
  if (player.value) currentSeconds.value = player.value.currentTime;
}

function onPlay() {
  hasActivity = true;
}

function onSeeked() {
  if (restoring) {
    restoring = false;
    return;
  }
  hasActivity = true;
  void flushProgress();
}

function onEnded() {
  completed.value = true;
  void flushProgress();
}

function onVideoError() {
  void flushProgress();
  videoError.value = '视频暂不可用，请重试。';
}

function flushProgress() {
  const video = player.value;
  if (!hasActivity || restoring || !video?.readyState || !Number.isFinite(video.currentTime)) return saveQueue;
  const progress: LessonProgress = { positionSeconds: Math.floor(video.currentTime), completed: completed.value };
  // 每个播放器按顺序保存，避免较早的进度请求最后返回，把位置覆盖回去。
  saveQueue = saveQueue.then(async () => {
    if (!isCurrentAccount()) return;
    if (lastSaved?.positionSeconds === progress.positionSeconds && lastSaved.completed === progress.completed) {
      saveError.value = false;
      return;
    }
    const result = await saveLessonProgress(courseId, lessonId, progress);
    if (result.error !== null) {
      saveError.value = true;
      return;
    }
    lastSaved = progress;
    saveError.value = false;
    if (active) emit('saved', lessonId, progress);
  });
  return saveQueue;
}

function pauseAndSave() {
  player.value?.pause();
  return flushProgress();
}

function onVisibilityChange() {
  if (document.visibilityState === 'hidden') void flushProgress();
}

useIntervalFn(() => {
  if (player.value && !player.value.paused) void flushProgress();
}, 10_000);

useIntervalFn(() => {
  if (hasSession.value && !videoError.value && isCurrentAccount()) void openPlaybackSession();
}, 20 * 60_000);

onMounted(() => {
  document.addEventListener('visibilitychange', onVisibilityChange);
  window.addEventListener('pagehide', flushProgress);
  void openVideo();
});

onBeforeUnmount(() => {
  void flushProgress();
  active = false;
  document.removeEventListener('visibilitychange', onVisibilityChange);
  window.removeEventListener('pagehide', flushProgress);
});

defineExpose({ pauseAndSave });
</script>

<template>
  <section class="player-panel" aria-label="课程播放器">
    <div class="player-heading">
      <h2>{{ lesson.title }}</h2>
      <NTag v-if="completed" size="small" type="success" :bordered="false">已看完</NTag>
    </div>
    <div class="video-frame">
      <video
        v-if="hasSession && !videoError"
        ref="player"
        :src="videoURL"
        :aria-label="lesson.title"
        controls
        playsinline
        preload="metadata"
        @loadedmetadata="restorePosition"
        @timeupdate="updatePosition"
        @play="onPlay"
        @seeked="onSeeked"
        @pause="flushProgress"
        @ended="onEnded"
        @error="onVideoError"
      ></video>
      <div v-else-if="videoError" class="video-placeholder" role="alert">
        <p>{{ videoError }}</p>
        <NButton size="small" @click="openVideo">重试播放</NButton>
      </div>
      <div v-else class="video-placeholder" role="status">准备视频…</div>
    </div>
    <div v-if="resumeLabel || saveError" class="player-note">
      <p v-if="resumeLabel">{{ resumeLabel }}</p>
      <p v-if="saveError" role="alert">
        进度暂未保存。
        <NButton text type="primary" @click="flushProgress">重试</NButton>
      </p>
    </div>
  </section>
</template>

<style scoped>
.player-panel {
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--catalog-line);
  border-radius: 12px;
  background: var(--catalog-surface);
}

.player-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
}

.player-heading h2 {
  font-size: 18px;
  font-weight: 650;
  overflow-wrap: anywhere;
}

.video-frame {
  display: grid;
  width: 100%;
  aspect-ratio: 16 / 9;
  place-items: center;
  overflow: hidden;
  background: #090d0b;
  color: #e3ebe6;
}

.video-frame video {
  width: 100%;
  height: 100%;
}

.video-placeholder {
  display: grid;
  justify-items: center;
  gap: 12px;
  padding: 16px;
  text-align: center;
}

.player-note {
  display: grid;
  gap: 6px;
  padding: 12px 18px;
  color: var(--catalog-muted);
  font-size: 13px;
}
</style>
