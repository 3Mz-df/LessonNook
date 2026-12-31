<script setup lang="ts">
import { computed, ref, useTemplateRef, watch } from 'vue';
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router';
import { formatPlaybackTime } from '@/utils/eams';
import { fetchLearningCourse, fetchLearningCourses } from '@/service/api/learning';
import type { LearningCourse, LearningCourseDetail, LessonProgress } from '@/service/api/learning';
import type { PageResult } from '@/service/api/types';
import type { RequestResult } from '@/service/request/eams';
import { useRequestResource } from '@/hooks/common/use-request-resource';
import { isCatalogId, parseCatalogPage } from '../catalog/shared';
import CatalogShell from '../catalog/catalog-shell.vue';
import LearningPlayer from './learning-player.vue';

defineOptions({ name: 'LearningPage' });

type LearningLocation = { id: string; page: number };
const route = useRoute();
const router = useRouter();
const courseId = computed(() => (typeof route.params.courseId === 'string' ? route.params.courseId : ''));
const location = computed<LearningLocation>(() => ({ id: courseId.value, page: parseCatalogPage(route.query.page) }));
const { data, loading, loadError, reload } = useRequestResource(location, load);
const detail = computed(() => (data.value && 'lessons' in data.value ? data.value : null));
const courses = computed(() => (data.value && 'list' in data.value ? data.value : null));
const player = useTemplateRef<InstanceType<typeof LearningPlayer>>('player');
const selectedId = ref<number | null>(null);
const selectedLesson = computed(() => detail.value?.lessons.find(lesson => lesson.id === selectedId.value) ?? null);
const playableLessons = computed(() => detail.value?.lessons.filter(lesson => lesson.videoAvailable) ?? []);
const completedCount = computed(() => playableLessons.value.filter(lesson => lesson.completed).length);
const switching = ref(false);

function changePage(page: number) {
  void router.push({ path: '/learning', query: page > 1 ? { page } : undefined });
}

function load(
  { id, page }: LearningLocation,
  signal: AbortSignal
): Promise<RequestResult<PageResult<LearningCourse> | LearningCourseDetail>> {
  if (!id) return fetchLearningCourses(page, signal);
  return isCatalogId(id) ? fetchLearningCourse(id, signal) : Promise.resolve({ data: null, error: '课程编号无效' });
}

async function selectLesson(lessonId: number) {
  if (switching.value || selectedId.value === lessonId) return;
  switching.value = true;
  try {
    await player.value?.pauseAndSave();
    selectedId.value = lessonId;
  } finally {
    switching.value = false;
  }
}

function updateProgress(lessonId: number, progress: LessonProgress) {
  if (!detail.value) return;
  data.value = {
    ...detail.value,
    lastLessonId: lessonId,
    lessons: detail.value.lessons.map(lesson => (lesson.id === lessonId ? { ...lesson, ...progress } : lesson))
  };
}

watch(detail, (current, previous) => {
  if (!current) {
    selectedId.value = null;
    return;
  }
  if (current.id === previous?.id) return;
  const playable = playableLessons.value;
  selectedId.value = (playable.find(lesson => lesson.id === current.lastLessonId) ?? playable[0])?.id ?? null;
});

onBeforeRouteLeave(async () => {
  await player.value?.pauseAndSave();
});

onBeforeRouteUpdate(async (to, from) => {
  if (to.params.courseId !== from.params.courseId) await player.value?.pauseAndSave();
});
</script>

<template>
  <CatalogShell :busy="loading">
    <RouterLink v-if="courseId" class="learning-back" to="/learning">← 返回我的课程</RouterLink>
    <h1 v-else class="learning-title">我的课程</h1>

    <div v-if="loading" class="learning-empty" role="status">加载中…</div>
    <div v-else-if="loadError" class="learning-empty" role="alert">
      <p>{{ loadError }}</p>
      <NButton size="small" @click="reload">重试</NButton>
    </div>

    <article v-else-if="detail">
      <div class="learning-heading">
        <h1 class="learning-title">{{ detail.courseName }}</h1>
        <p v-if="detail.description" class="learning-description">{{ detail.description }}</p>
      </div>
      <div class="learning-workspace">
        <LearningPlayer
          v-if="selectedLesson"
          :key="selectedLesson.id"
          ref="player"
          :course-id="detail.id"
          :lesson="selectedLesson"
          @saved="updateProgress"
        />
        <div v-else class="learning-empty">暂无可播放的课节</div>
        <section class="lesson-list" aria-labelledby="lesson-list-title">
          <div class="lesson-list-header">
            <h2 id="lesson-list-title">课节目录</h2>
            <span v-if="playableLessons.length">已完成 {{ completedCount }} / {{ playableLessons.length }} 节</span>
            <span v-else>共 {{ detail.lessons.length }} 节</span>
          </div>
          <ol v-if="detail.lessons.length" class="lesson-items">
            <li v-for="(lesson, index) in detail.lessons" :key="lesson.id">
              <button
                type="button"
                class="lesson-item"
                :class="{ 'lesson-item-active': lesson.id === selectedId }"
                :aria-current="lesson.id === selectedId ? 'true' : undefined"
                :disabled="!lesson.videoAvailable || switching"
                @click="selectLesson(lesson.id)"
              >
                <span class="lesson-number">{{ String(index + 1).padStart(2, '0') }}</span>
                <span class="lesson-info">
                  <strong>{{ lesson.title }}</strong>
                  <small v-if="!lesson.videoAvailable">暂无视频</small>
                  <small v-else-if="lesson.completed">已看完</small>
                  <small v-else-if="lesson.positionSeconds">
                    已看到 {{ formatPlaybackTime(lesson.positionSeconds) }}
                  </small>
                  <small v-else>未学习</small>
                </span>
                <span v-if="lesson.id === selectedId" class="lesson-current">当前课节</span>
              </button>
            </li>
          </ol>
          <p v-else class="lesson-empty">暂无课节</p>
        </section>
      </div>
    </article>

    <template v-else-if="courses">
      <ul v-if="courses.list.length" class="learning-list">
        <li v-for="course in courses.list" :key="course.id" class="learning-card">
          <div class="learning-card-heading">
            <h2>{{ course.courseName }}</h2>
            <NTag v-if="!course.available" size="small" :bordered="false">已下架</NTag>
          </div>
          <p v-if="course.description" class="learning-description">{{ course.description }}</p>
          <div v-if="course.lessonCount > 0" class="learning-completion">
            <p class="learning-progress">已完成 {{ course.completedLessons }} / {{ course.lessonCount }} 节视频</p>
            <progress :value="course.completedLessons" :max="course.lessonCount" aria-label="课程完成进度"></progress>
          </div>
          <p v-if="course.lastLessonTitle" class="learning-progress">
            上次学习：{{ course.lastLessonTitle }} · {{ formatPlaybackTime(course.positionSeconds) }}
          </p>
          <p v-else class="learning-progress">还没有开始学习</p>
          <RouterLink v-if="course.available" class="learning-action" :to="`/learning/${course.id}`">
            {{ course.lastLessonTitle ? '继续学习' : '开始学习' }} →
          </RouterLink>
          <p v-else class="learning-progress">暂不可播放，学习进度已保留</p>
        </li>
      </ul>
      <div v-else class="learning-empty">
        <p>{{ courses.total ? '当前页没有课程' : '还没有领取课程' }}</p>
        <RouterLink class="learning-action" :to="courses.total ? '/learning' : '/courses'">
          {{ courses.total ? '返回第一页' : '浏览公开课程' }}
        </RouterLink>
      </div>
      <NPagination
        v-if="courses.pages > 1 && courses.list.length"
        class="learning-pagination"
        :page="courses.pageNum"
        :page-count="courses.pages"
        :page-slot="5"
        @update:page="changePage"
      />
    </template>
  </CatalogShell>
</template>

<style scoped>
.learning-title {
  margin-bottom: 18px;
  font-size: clamp(28px, 4vw, 38px);
  font-weight: 700;
  line-height: 1.25;
  overflow-wrap: anywhere;
}

.learning-back,
.learning-action {
  width: fit-content;
  color: var(--catalog-accent);
  font-weight: 650;
}

.learning-back {
  display: inline-block;
  margin-bottom: 14px;
}

.learning-action {
  padding: 7px 12px;
  border-radius: 6px;
  background: var(--catalog-active-bg);
}

.learning-back:focus-visible,
.learning-action:focus-visible,
.lesson-item:focus-visible {
  outline: 2px solid var(--catalog-accent);
  outline-offset: 2px;
}

.learning-description,
.learning-progress {
  color: var(--catalog-muted);
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.learning-heading {
  margin-bottom: 22px;
}

.learning-heading .learning-title {
  margin-bottom: 8px;
}

.learning-card,
.lesson-list,
.learning-empty {
  border: 1px solid var(--catalog-line);
  border-radius: 12px;
  background: var(--catalog-surface);
}

.learning-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 320px), 1fr));
  gap: 14px;
}

.learning-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px;
}

.learning-card-heading,
.lesson-list-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.learning-card-heading h2,
.lesson-list-header h2 {
  font-size: 17px;
  font-weight: 650;
  overflow-wrap: anywhere;
}

.learning-card .learning-description {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.learning-progress {
  font-size: 13px;
}

.learning-completion {
  display: grid;
  gap: 4px;
}

.learning-completion progress {
  width: 100%;
  height: 7px;
  accent-color: var(--catalog-accent);
}

.learning-card > .learning-action {
  margin-top: auto;
}

.learning-empty {
  display: grid;
  align-content: center;
  justify-items: center;
  gap: 12px;
  min-height: 130px;
  padding: 16px;
  color: var(--catalog-muted);
  text-align: center;
}

.learning-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(235px, 29%);
  align-items: start;
  gap: 16px;
}

.lesson-list-header {
  padding: 14px;
  border-bottom: 1px solid var(--catalog-line);
}

.lesson-list-header span,
.lesson-empty {
  color: var(--catalog-muted);
  font-size: 13px;
}

.lesson-empty,
.lesson-items {
  padding: 10px;
}

.lesson-items {
  max-height: 460px;
  overflow: auto;
}

.lesson-item {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 10px;
  padding: 10px 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
}

.lesson-item:disabled {
  opacity: 0.55;
  cursor: default;
}

.lesson-item:hover:not(:disabled),
.lesson-item-active {
  background: var(--catalog-active-bg);
}

.lesson-number {
  color: var(--catalog-muted);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.lesson-info {
  display: grid;
  flex: 1;
  min-width: 0;
  gap: 2px;
  overflow-wrap: anywhere;
}

.lesson-info small,
.lesson-current {
  color: var(--catalog-muted);
  font-size: 12px;
}

.lesson-current {
  color: var(--catalog-accent);
  white-space: nowrap;
}

.learning-pagination {
  justify-content: center;
  margin-top: 20px;
}

@media (max-width: 720px) {
  .learning-workspace {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
