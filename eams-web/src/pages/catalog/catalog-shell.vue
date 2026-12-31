<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import { $t } from '@/locales';
import { useAuthStore } from '@/store/modules/auth';

defineOptions({ name: 'CatalogShell' });

defineProps<{ busy?: boolean }>();

const route = useRoute();
const authStore = useAuthStore();
const isAdmin = computed(() => authStore.userInfo.roles.includes('ADMIN'));
</script>

<template>
  <div class="catalog-page">
    <header class="catalog-header">
      <div class="catalog-width catalog-header-inner">
        <RouterLink to="/courses" class="catalog-brand" :aria-label="$t('system.title')">
          <SystemLogo class="size-32px shrink-0" aria-hidden="true" />
          <span class="catalog-brand-text">
            <strong>{{ $t('system.brandName') }}</strong>
            <span class="catalog-brand-subtitle">{{ $t('system.brandSubtitle') }}</span>
          </span>
        </RouterLink>
        <nav class="catalog-nav" aria-label="课程导航">
          <RouterLink
            to="/courses"
            :class="{ 'catalog-nav-active': route.name === 'catalog-course' || route.name === 'catalog-creator' }"
          >
            公开课程
          </RouterLink>
          <RouterLink to="/shop" :class="{ 'catalog-nav-active': route.name === 'shop' }">课程套餐</RouterLink>
          <RouterLink
            v-if="authStore.canLearn"
            to="/learning"
            :class="{ 'catalog-nav-active': route.name === 'learning' }"
          >
            我的课程
          </RouterLink>
          <RouterLink v-if="authStore.isLogin" to="/">{{ isAdmin ? '管理后台' : '个人中心' }}</RouterLink>
          <RouterLink v-else :to="{ path: '/login', query: { redirect: route.fullPath } }">登录 / 注册</RouterLink>
        </nav>
      </div>
    </header>
    <main class="catalog-width catalog-content" :aria-busy="busy || undefined">
      <slot />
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
  --catalog-active-bg: #e9f4ee;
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
  --catalog-active-bg: #243c33;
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
.catalog-nav {
  display: flex;
  align-items: center;
  gap: 12px;
}

.catalog-header-inner {
  justify-content: space-between;
  flex-wrap: wrap;
  min-height: 66px;
  padding-block: 10px;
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

.catalog-nav {
  flex-wrap: wrap;
  gap: 4px 10px;
}

.catalog-nav a {
  padding: 6px 10px;
  border-radius: 6px;
  color: var(--catalog-muted);
  font-weight: 600;
  white-space: nowrap;
}

.catalog-nav .catalog-nav-active,
.catalog-nav a:hover {
  background: var(--catalog-active-bg);
  color: var(--catalog-accent);
}

.catalog-brand:focus-visible,
.catalog-nav a:focus-visible {
  outline: 2px solid var(--catalog-accent);
  outline-offset: 2px;
}

.catalog-content {
  padding-block: clamp(24px, 4vw, 48px);
}
</style>
