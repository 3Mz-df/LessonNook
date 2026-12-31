<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { fetchCatalogPackage, fetchCatalogPackages } from '@/service/api/catalog';
import type { CatalogPackage, CatalogPackageDetail } from '@/service/api/catalog';
import type { PageResult } from '@/service/api/types';
import type { RequestResult } from '@/service/request/eams';
import { useRequestResource } from '@/hooks/common/use-request-resource';
import { isCatalogId, parseCatalogPage } from './shared';
import CatalogEnrollmentAction from './catalog-enrollment-action.vue';
import CatalogLessonOutline from './catalog-lesson-outline.vue';
import CatalogShell from './catalog-shell.vue';
import { useCatalogEnrollment } from './use-catalog-enrollment';
import type { EnrollmentSource } from './use-catalog-enrollment';

defineOptions({ name: 'CatalogPage' });

type PackageLocation = { id: string; page: number };
const route = useRoute();
const router = useRouter();
const packageId = computed(() => (typeof route.params.id === 'string' ? route.params.id : ''));
const location = computed<PackageLocation>(() => ({ id: packageId.value, page: parseCatalogPage(route.query.page) }));
const { data, loading, loadError, reload } = useRequestResource(location, loadCatalog);
const packageDetail = computed(() => (data.value && 'packageInfo' in data.value ? data.value : null));
const pageResult = computed(() => (data.value && 'list' in data.value ? data.value : null));
const enrollmentSource = computed<EnrollmentSource | null>(() => {
  const info = packageDetail.value?.packageInfo;
  return info ? { kind: 'package', packageId: info.id, free: info.price === 0 } : null;
});
const { enrolledIds, enrollmentLoading, enrollmentError, enrollingId, retryEnrollment, claim } =
  useCatalogEnrollment(enrollmentSource);
const currency = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });

function formatPrice(price: number) {
  return price === 0 ? '免费' : currency.format(price);
}

function changePage(page: number) {
  void router.push({ path: '/shop', query: page === 1 ? undefined : { page } });
}

function loadCatalog(
  { id, page }: PackageLocation,
  signal: AbortSignal
): Promise<RequestResult<PageResult<CatalogPackage> | CatalogPackageDetail>> {
  if (!id) return fetchCatalogPackages(page, signal);
  return isCatalogId(id) ? fetchCatalogPackage(id, signal) : Promise.resolve({ data: null, error: '套餐编号无效' });
}
</script>

<template>
  <CatalogShell :busy="loading">
    <h1 v-if="!packageId" class="catalog-title">课程套餐</h1>

    <div v-if="loading" class="catalog-state" role="status">加载中…</div>
    <div v-else-if="loadError" class="catalog-state" role="alert">
      <p>{{ loadError }}</p>
      <NButton size="small" @click="reload">重试</NButton>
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
        <NButton text type="primary" @click="retryEnrollment">重试</NButton>
      </NAlert>
      <ul v-if="packageDetail.courses.length" class="catalog-courses">
        <li v-for="course in packageDetail.courses" :key="course.id" class="catalog-course">
          <div>
            <h3>
              <RouterLink
                class="catalog-course-title"
                :to="{ name: 'catalog-course', params: { courseId: course.id } }"
              >
                {{ course.courseName }}
              </RouterLink>
            </h3>
            <p v-if="course.description" class="catalog-description">{{ course.description }}</p>
          </div>
          <CatalogEnrollmentAction
            :course-id="course.id"
            :free="packageDetail.packageInfo.price === 0"
            :enrolled="enrolledIds.has(course.id)"
            :loading="enrollmentLoading"
            :saving="enrollingId === course.id"
            :disabled="Boolean(enrollmentError) || enrollingId !== null"
            @claim="claim(course.id)"
          />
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

.catalog-course-title:hover {
  color: var(--catalog-accent);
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
