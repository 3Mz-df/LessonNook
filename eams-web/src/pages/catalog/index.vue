<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { fetchCatalogPackage, fetchCatalogPackages } from '@/service/api/catalog';
import type { CatalogPackage, CatalogPackageDetail } from '@/service/api/catalog';
import { enrollCourse, fetchEnrolledCourseIds } from '@/service/api/learning';
import type { PageResult } from '@/service/api/types';
import { useAuthStore } from '@/store/modules/auth';
import CatalogLessonOutline from './catalog-lesson-outline.vue';
import CatalogShell from './catalog-shell.vue';

defineOptions({ name: 'CatalogPage' });

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const packageId = computed(() => (typeof route.params.id === 'string' && route.params.id ? route.params.id : null));
const pageNum = computed(() => {
  const value = typeof route.query.page === 'string' ? Number(route.query.page) : 1;
  return Number.isSafeInteger(value) && value > 0 ? value : 1;
});
const pageResult = shallowRef<PageResult<CatalogPackage> | null>(null);
const packageDetail = shallowRef<CatalogPackageDetail | null>(null);
const loading = ref(true);
const loadError = ref('');
const reloadCount = ref(0);
const enrollmentRetry = ref(0);
const enrollmentLoading = ref(false);
const enrollmentError = ref('');
const enrollingId = ref<number | null>(null);
const enrolledIds = shallowRef(new Set<number>());
const loginToClaim = computed(() => ({ path: '/login', query: { redirect: route.fullPath } }));
const currency = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });

function formatPrice(price: number) {
  return price === 0 ? '免费' : currency.format(price);
}

function changePage(page: number) {
  void router.push({ path: '/shop', query: page === 1 ? undefined : { page } });
}

function retry() {
  reloadCount.value += 1;
}

async function loadDetail(id: string, signal: AbortSignal) {
  if (!/^[1-9][0-9]*$/.test(id)) {
    loadError.value = '套餐编号无效';
    return;
  }
  const result = await fetchCatalogPackage(id, signal);
  // 路由切换时丢弃旧请求，避免上一页的结果盖住当前页。
  if (signal.aborted) return;
  packageDetail.value = result.data;
  loadError.value = result.error ?? '';
}

async function loadList(page: number, signal: AbortSignal) {
  const result = await fetchCatalogPackages(page, signal);
  if (signal.aborted) return;
  pageResult.value = result.data;
  loadError.value = result.error ?? '';
}

watch(
  [packageId, pageNum, reloadCount],
  async ([id, page], _previous, onCleanup) => {
    const request = new AbortController();
    onCleanup(() => request.abort());
    loading.value = true;
    loadError.value = '';
    pageResult.value = null;
    packageDetail.value = null;

    if (id) {
      await loadDetail(id, request.signal);
    } else {
      await loadList(page, request.signal);
    }

    if (!request.signal.aborted) loading.value = false;
  },
  { immediate: true }
);

watch(
  [packageId, () => authStore.canLearn, () => authStore.token, enrollmentRetry],
  async ([id, canLearn], _previous, onCleanup) => {
    const request = new AbortController();
    onCleanup(() => request.abort());
    enrolledIds.value = new Set();
    enrollmentError.value = '';
    enrollmentLoading.value = false;
    if (!id || !canLearn || !/^[1-9][0-9]*$/.test(id)) return;

    enrollmentLoading.value = true;
    const result = await fetchEnrolledCourseIds(id, request.signal);
    if (request.signal.aborted) return;
    if (result.error === null) enrolledIds.value = new Set(result.data);
    else enrollmentError.value = result.error;
    enrollmentLoading.value = false;
  },
  { immediate: true }
);

async function claim(courseId: number) {
  const id = packageId.value;
  const token = authStore.token;
  if (!id || !authStore.canLearn || enrollingId.value !== null || packageDetail.value?.packageInfo.price !== 0) return;

  enrollingId.value = courseId;
  try {
    const result = await enrollCourse(id, courseId);
    if (result.error !== null || packageId.value !== id || authStore.token !== token) return;
    enrolledIds.value = new Set([...enrolledIds.value, courseId]);
    window.$message?.success('领取成功，已加入我的课程');
  } finally {
    enrollingId.value = null;
  }
}
</script>

<template>
  <CatalogShell :busy="loading">
    <h1 v-if="!packageId" class="catalog-title">课程套餐</h1>

    <div v-if="loading" class="catalog-state" role="status">加载中…</div>
    <div v-else-if="loadError" class="catalog-state" role="alert">
      <p>{{ loadError }}</p>
      <NButton size="small" @click="retry">重试</NButton>
    </div>

    <article v-else-if="packageDetail">
      <div class="catalog-summary">
        <h1 class="catalog-title">{{ packageDetail.packageInfo.packageName }}</h1>
        <p v-if="packageDetail.packageInfo.description" class="catalog-description">
          {{ packageDetail.packageInfo.description }}
        </p>
        <p class="catalog-price">{{ formatPrice(packageDetail.packageInfo.price) }}</p>
      </div>

      <h2 class="catalog-section-title">课程目录</h2>
      <NAlert v-if="enrollmentError" type="warning" class="catalog-enrollment-error">
        暂时无法查询领取状态。
        <NButton text type="primary" @click="enrollmentRetry += 1">重试</NButton>
      </NAlert>
      <ul v-if="packageDetail.courses.length" class="catalog-courses">
        <li v-for="course in packageDetail.courses" :key="course.id" class="catalog-course">
          <div>
            <h3>{{ course.courseName }}</h3>
            <p v-if="course.description" class="catalog-description">{{ course.description }}</p>
          </div>
          <div class="catalog-course-action">
            <template v-if="enrolledIds.has(course.id)">
              <span class="catalog-enrolled">已领取</span>
              <RouterLink class="catalog-link" :to="`/learning/${course.id}`">去学习 →</RouterLink>
            </template>
            <span v-else-if="enrollmentLoading" class="catalog-description">查询中…</span>
            <span v-else-if="packageDetail.packageInfo.price !== 0" class="catalog-description">暂未开放购买</span>
            <RouterLink v-else-if="!authStore.isLogin" class="catalog-link" :to="loginToClaim">登录后领取</RouterLink>
            <NButton
              v-else-if="authStore.canLearn && !enrollmentError"
              type="primary"
              size="small"
              :disabled="enrollingId !== null && enrollingId !== course.id"
              :loading="enrollingId === course.id"
              @click="claim(course.id)"
            >
              免费领取
            </NButton>
          </div>
          <CatalogLessonOutline :course-id="course.id" />
        </li>
      </ul>
      <div v-else class="catalog-state">暂无已上架课程</div>
    </article>

    <template v-else-if="pageResult">
      <ul v-if="pageResult.list.length" class="catalog-grid">
        <li v-for="item in pageResult.list" :key="item.id">
          <RouterLink :to="`/shop/${item.id}`" class="catalog-card">
            <h2>{{ item.packageName }}</h2>
            <p v-if="item.description" class="catalog-description">{{ item.description }}</p>
            <div class="catalog-card-footer">
              <span class="catalog-price">{{ formatPrice(item.price) }}</span>
              <span class="catalog-link">
                查看详情
                <span aria-hidden="true">→</span>
              </span>
            </div>
          </RouterLink>
        </li>
      </ul>
      <div v-else class="catalog-state">
        <p>{{ pageResult.total ? '当前页没有套餐' : '暂无已上架套餐' }}</p>
        <RouterLink v-if="pageResult.total" to="/shop" class="catalog-link">返回第一页</RouterLink>
      </div>
      <NPagination
        v-if="pageResult.pages > 1 && pageResult.list.length"
        class="catalog-pagination"
        :page="pageResult.pageNum"
        :page-count="pageResult.pages"
        :page-slot="5"
        @update:page="changePage"
      />
    </template>
  </CatalogShell>
</template>

<style scoped>
.catalog-card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.catalog-title {
  margin: 0 0 24px;
  font-size: clamp(28px, 5vw, 44px);
  font-weight: 700;
  line-height: 1.22;
  overflow-wrap: anywhere;
}

.catalog-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 285px), 1fr));
  gap: 16px;
}

.catalog-card,
.catalog-summary,
.catalog-courses,
.catalog-state {
  background: var(--catalog-surface);
  border: 1px solid var(--catalog-line);
  border-radius: 16px;
}

.catalog-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  height: 100%;
  min-height: 184px;
  padding: 22px;
}

.catalog-card:hover {
  border-color: var(--catalog-accent);
}

.catalog-link:focus-visible,
.catalog-card:focus-visible {
  outline: 2px solid var(--catalog-accent);
  outline-offset: 4px;
}

.catalog-card h2,
.catalog-course h3,
.catalog-section-title {
  font-size: 18px;
  font-weight: 650;
  overflow-wrap: anywhere;
}

.catalog-card .catalog-description {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.catalog-card-footer {
  flex-wrap: wrap;
  margin-top: auto;
}

.catalog-link,
.catalog-price {
  color: var(--catalog-accent);
  font-weight: 650;
}

.catalog-price {
  font-size: 22px;
  font-variant-numeric: tabular-nums;
}

.catalog-summary {
  padding: clamp(20px, 5vw, 40px);
}

.catalog-summary .catalog-price {
  margin-top: 16px;
}

.catalog-description {
  color: var(--catalog-muted);
  line-height: 1.65;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.catalog-section-title {
  margin-block: 26px 12px;
}

.catalog-course {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 24px;
  padding: 18px 22px;
}

.catalog-course > div:first-child {
  flex: 1 1 280px;
  min-width: 0;
}

.catalog-course-action {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.catalog-enrolled {
  padding: 2px 8px;
  border-radius: 4px;
  background: var(--catalog-active-bg);
  color: var(--catalog-accent);
  font-size: 12px;
}

.catalog-enrollment-error {
  margin-bottom: 12px;
}

.catalog-course + .catalog-course {
  border-top: 1px solid var(--catalog-line);
}

.catalog-course p {
  margin-top: 6px;
}

.catalog-state {
  display: flex;
  min-height: 132px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 18px;
  color: var(--catalog-muted);
  text-align: center;
}

.catalog-pagination {
  justify-content: center;
  margin-top: 24px;
}
</style>
