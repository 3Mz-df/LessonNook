<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { fetchCatalogPackage, fetchCatalogPackages } from '@/service/api/catalog';
import type { CatalogPackage, CatalogPackageDetail } from '@/service/api/catalog';
import type { PageResult } from '@/service/api/types';
import { $t } from '@/locales';
import { useAuthStore } from '@/store/modules/auth';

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
const currency = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });

function formatPrice(price: number) {
  return currency.format(price);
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
</script>

<template>
  <div class="catalog-page">
    <header class="catalog-header">
      <div class="catalog-width catalog-header-inner">
        <RouterLink to="/shop" class="catalog-brand" :aria-label="$t('system.title')">
          <SystemLogo class="size-32px shrink-0" aria-hidden="true" />
          <span class="catalog-brand-text">
            <strong>{{ $t('system.brandName') }}</strong>
            <span class="catalog-brand-subtitle">{{ $t('system.brandSubtitle') }}</span>
          </span>
        </RouterLink>
        <NSpace :size="16" align="center">
          <RouterLink v-if="packageId" to="/shop" class="catalog-link">返回课程套餐</RouterLink>
          <RouterLink v-if="authStore.isLogin" to="/" class="catalog-link">返回首页</RouterLink>
          <RouterLink v-else to="/login" class="catalog-link">登录 / 注册</RouterLink>
        </NSpace>
      </div>
    </header>

    <main class="catalog-width catalog-content" :aria-busy="loading">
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
        <ul v-if="packageDetail.courses.length" class="catalog-courses">
          <li v-for="course in packageDetail.courses" :key="course.id" class="catalog-course">
            <h3>{{ course.courseName }}</h3>
            <p v-if="course.description" class="catalog-description">{{ course.description }}</p>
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
    </main>
  </div>
</template>

<style scoped>
.catalog-page {
  --catalog-bg: #f5f6f2;
  --catalog-surface: #fff;
  --catalog-text: #192723;
  --catalog-muted: #52635d;
  --catalog-line: #dce4df;
  --catalog-accent: #126b56;
  min-height: 100dvh;
  background: var(--catalog-bg);
  color: var(--catalog-text);
}

:global(.dark .catalog-page) {
  --catalog-bg: #101614;
  --catalog-surface: #19211e;
  --catalog-text: #edf3ef;
  --catalog-muted: #aebdb6;
  --catalog-line: #303c36;
  --catalog-accent: #8ed2b9;
}

.catalog-width {
  width: min(1080px, calc(100% - 36px));
  margin-inline: auto;
}

.catalog-header {
  border-bottom: 1px solid var(--catalog-line);
  background: var(--catalog-surface);
}

.catalog-header-inner,
.catalog-brand,
.catalog-card-footer {
  display: flex;
  align-items: center;
  gap: 12px;
}

.catalog-header-inner,
.catalog-card-footer {
  justify-content: space-between;
}

.catalog-header-inner {
  min-height: 66px;
}

.catalog-brand-text {
  display: grid;
  gap: 2px;
  font-family: var(--eams-display-font);
  font-size: 19px;
  line-height: 1.25;
  letter-spacing: 0.06em;
}

.catalog-brand-subtitle {
  color: var(--catalog-muted);
  font-size: 11px;
  letter-spacing: 0.04em;
}

.catalog-content {
  padding-block: clamp(28px, 6vw, 64px);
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

.catalog-brand:focus-visible,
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
  padding: 18px 22px;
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
