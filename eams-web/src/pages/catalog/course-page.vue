<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { fetchCatalogCourse, fetchCatalogCourses, fetchCatalogCreator } from '@/service/api/catalog';
import type { CatalogCourse, CatalogCourseDetail, CatalogCreatorPage } from '@/service/api/catalog';
import type { PageResult } from '@/service/api/types';
import type { RequestResult } from '@/service/request/eams';
import { useRequestResource } from '@/hooks/common/use-request-resource';
import { isCatalogId, parseCatalogPage } from './shared';
import CatalogEnrollmentAction from './catalog-enrollment-action.vue';
import CatalogLessonOutline from './catalog-lesson-outline.vue';
import CatalogShell from './catalog-shell.vue';
import { useCatalogEnrollment } from './use-catalog-enrollment';
import type { EnrollmentSource } from './use-catalog-enrollment';

defineOptions({ name: 'CatalogCoursePage' });

type CatalogLocation = { courseId: string; creatorId: string; page: number };
type CatalogResponse = CatalogCourseDetail | CatalogCreatorPage | PageResult<CatalogCourse>;

const route = useRoute();
const router = useRouter();
const current = computed<CatalogLocation>(() => ({
  courseId: typeof route.params.courseId === 'string' ? route.params.courseId : '',
  creatorId: typeof route.params.creatorId === 'string' ? route.params.creatorId : '',
  page: parseCatalogPage(route.query.page)
}));
const { data, loading, loadError, reload } = useRequestResource(current, load);
const courseDetail = computed(() => (data.value && 'lessons' in data.value ? data.value : null));
const authorPage = computed(() => (data.value && 'courses' in data.value ? data.value : null));
const courses = computed(() => authorPage.value?.courses ?? (data.value && 'list' in data.value ? data.value : null));
const course = computed(() => courseDetail.value?.course ?? null);
const featuredAuthor = computed(() => courseDetail.value?.creator ?? null);
const previewCount = computed(() => courseDetail.value?.lessons.filter(item => item.previewAvailable).length ?? 0);
const lessonCount = computed(() => courseDetail.value?.lessons.length ?? 0);
const enrollmentSource = computed<EnrollmentSource | null>(() => {
  const item = course.value;
  return item ? { kind: 'course', courseId: item.id, packageId: item.freePackageId } : null;
});
const { enrolledIds, enrollmentLoading, enrollmentError, enrollingId, retryEnrollment, claim } =
  useCatalogEnrollment(enrollmentSource);

function load(location: CatalogLocation, signal: AbortSignal): Promise<RequestResult<CatalogResponse>> {
  if (location.courseId) {
    return isCatalogId(location.courseId)
      ? fetchCatalogCourse(location.courseId, signal)
      : Promise.resolve({ data: null, error: '课程编号无效' });
  }
  if (location.creatorId) {
    return isCatalogId(location.creatorId)
      ? fetchCatalogCreator(location.creatorId, location.page, signal)
      : Promise.resolve({ data: null, error: '作者编号无效' });
  }
  return fetchCatalogCourses(location.page, signal);
}

function changePage(page: number) {
  const query = page > 1 ? { page } : undefined;
  const { creatorId } = current.value;
  void router.push(creatorId ? { name: 'catalog-creator', params: { creatorId }, query } : { path: '/courses', query });
}
</script>

<template>
  <CatalogShell :busy="loading">
    <RouterLink v-if="current.courseId || current.creatorId" class="back-link" to="/courses">← 返回公开课程</RouterLink>
    <div v-if="loading" class="empty-panel" role="status">加载中…</div>
    <div v-else-if="loadError" class="empty-panel" role="alert">
      <p>{{ loadError }}</p>
      <NButton size="small" @click="reload">重试</NButton>
    </div>
    <article v-else-if="courseDetail && course" class="course-page">
      <header class="course-hero">
        <div class="course-intro">
          <p class="course-author">
            <RouterLink
              v-if="featuredAuthor"
              :to="{ name: 'catalog-creator', params: { creatorId: featuredAuthor.id } }"
            >
              {{ featuredAuthor.displayName }} →
            </RouterLink>
            <span v-else>课作间</span>
          </p>
          <h1>{{ course.courseName }}</h1>
          <p v-if="course.description" class="body-copy">{{ course.description }}</p>
        </div>
        <aside class="course-summary" aria-label="课程概览">
          <strong class="summary-price">{{ course.freePackageId ? '免费学习' : '课程概要' }}</strong>
          <p class="body-copy">{{ lessonCount }} 节课 · {{ previewCount }} 节可试看</p>
          <CatalogEnrollmentAction
            :course-id="course.id"
            :free="course.freePackageId !== null"
            :enrolled="enrolledIds.has(course.id)"
            :loading="enrollmentLoading"
            :saving="enrollingId === course.id"
            :disabled="Boolean(enrollmentError) || enrollingId !== null"
            @claim="claim(course.id)"
          />
          <NButton v-if="enrollmentError" text type="warning" @click="retryEnrollment">重试查询领取状态</NButton>
        </aside>
      </header>
      <div v-if="course.audience || course.learningObjectives" class="course-guide">
        <section v-if="course.learningObjectives" class="feature-panel">
          <h2>你会学到什么</h2>
          <p class="body-copy">{{ course.learningObjectives }}</p>
        </section>
        <section v-if="course.audience" class="feature-panel">
          <h2>适合谁学</h2>
          <p class="body-copy">{{ course.audience }}</p>
        </section>
      </div>
      <section class="lesson-section" aria-labelledby="public-course-outline">
        <h2 id="public-course-outline">课程目录</h2>
        <CatalogLessonOutline
          :key="course.id"
          :course-id="course.id"
          :preloaded="courseDetail.lessons"
          @reload="reload"
        />
      </section>
    </article>
    <template v-else-if="courses">
      <header v-if="authorPage" class="author-intro">
        <span class="author-mark" aria-hidden="true">{{ authorPage.creator.displayName.slice(0, 1) }}</span>
        <div>
          <p class="course-author">创作者</p>
          <h1>{{ authorPage.creator.displayName }}</h1>
          <p v-if="authorPage.creator.bio" class="body-copy">{{ authorPage.creator.bio }}</p>
        </div>
      </header>
      <h1 v-else class="directory-title">公开课程</h1>
      <h2 v-if="authorPage" class="directory-subtitle">发布的课程</h2>
      <ul v-if="courses.list.length" class="course-grid">
        <li v-for="item in courses.list" :key="item.id">
          <RouterLink :to="{ name: 'catalog-course', params: { courseId: item.id } }" class="course-card">
            <span class="course-level">{{ item.freePackageId ? '免费' : '公开课程' }}</span>
            <h3>{{ item.courseName }}</h3>
            <p v-if="item.description" class="body-copy">{{ item.description }}</p>
            <span class="card-link">查看课程 →</span>
          </RouterLink>
        </li>
      </ul>
      <div v-else class="empty-panel">
        {{ courses.total ? '当前页没有课程' : '暂无公开课程' }}
        <NButton v-if="courses.total" size="small" @click="changePage(1)">返回第一页</NButton>
      </div>
      <NPagination
        v-if="courses.pages > 1 && courses.list.length"
        class="course-pages"
        :page="courses.pageNum"
        :page-count="courses.pages"
        :page-slot="5"
        @update:page="changePage"
      />
    </template>
  </CatalogShell>
</template>

<style scoped>
.back-link,
.course-author,
.card-link {
  color: var(--catalog-accent);
  font-size: 14px;
  font-weight: 650;
}
.back-link {
  display: inline-block;
  margin-bottom: 18px;
}
.course-page,
.course-guide {
  display: grid;
  gap: 16px;
}
.course-hero,
.author-intro,
.feature-panel,
.course-card,
.empty-panel {
  border: 1px solid var(--catalog-line);
  border-radius: 12px;
  background: var(--catalog-surface);
}
.course-hero {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(180px, 29%);
  align-items: start;
  gap: 24px;
  padding: clamp(22px, 4vw, 40px);
}
.course-hero h1,
.author-intro h1,
.directory-title {
  font-size: clamp(26px, 4.7vw, 46px);
  font-weight: 700;
  line-height: 1.2;
  overflow-wrap: anywhere;
}
.course-author {
  margin-bottom: 10px;
}
.body-copy {
  color: var(--catalog-muted);
  line-height: 1.7;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}
.course-intro .body-copy,
.author-intro .body-copy {
  margin-top: 12px;
}
.course-summary,
.feature-panel,
.course-card {
  display: grid;
  gap: 10px;
  padding: 18px;
}
.course-summary {
  border-radius: 7px;
  background: var(--catalog-active-bg);
}
.summary-price {
  font-size: 20px;
}
.course-guide,
.course-grid {
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr));
}
.feature-panel h2,
.lesson-section h2,
.directory-subtitle,
.course-card h3 {
  font-size: 18px;
  font-weight: 650;
  overflow-wrap: anywhere;
}
.author-intro {
  display: flex;
  align-items: flex-start;
  gap: clamp(12px, 3vw, 24px);
  padding: clamp(20px, 4vw, 36px);
}
.author-mark {
  display: grid;
  width: clamp(42px, 6vw, 64px);
  aspect-ratio: 1;
  flex-shrink: 0;
  place-items: center;
  border-radius: 8px;
  background: var(--catalog-active-bg);
  color: var(--catalog-accent);
  font-size: clamp(19px, 3.5vw, 30px);
  font-weight: 700;
}
.directory-title,
.directory-subtitle {
  margin-block: 12px 20px;
}
.course-grid {
  display: grid;
  gap: 14px;
}
.course-card {
  align-content: start;
  height: 100%;
  min-height: 155px;
}
.course-card:hover {
  border-color: var(--catalog-accent);
}
.course-card .body-copy {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}
.course-level {
  color: var(--catalog-muted);
  font-size: 13px;
}
.empty-panel {
  display: grid;
  min-height: 132px;
  align-content: center;
  justify-items: center;
  gap: 10px;
  padding: 16px;
  color: var(--catalog-muted);
}
.course-pages {
  justify-content: center;
  margin-top: 20px;
}
@media (max-width: 650px) {
  .course-hero {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
