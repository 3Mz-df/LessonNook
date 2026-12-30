<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import { $t } from '@/locales';
import { useAppStore } from '@/store/modules/app';
import { useThemeStore } from '@/store/modules/theme';
import PwdLogin from './modules/pwd-login.vue';
import Register from './modules/register.vue';

defineOptions({ name: 'Login' });

const appStore = useAppStore();
const themeStore = useThemeStore();
const route = useRoute();
const entries = [
  { value: 'pwd-login', label: '用户登录' },
  { value: 'admin-login', label: '管理员登录' },
  { value: 'register', label: '用户注册' }
] as const;
const activeEntry = computed(() => {
  return entries.find(entry => entry.value === route.params.module)?.value ?? 'pwd-login';
});
</script>

<template>
  <div class="login-screen">
    <header class="login-tools">
      <ThemeSchemaSwitch
        :theme-schema="themeStore.themeScheme"
        :show-tooltip="true"
        aria-label="切换明暗主题"
        @switch="themeStore.toggleThemeScheme"
      />
      <LangSwitch
        v-if="themeStore.header.multilingual.visible"
        :lang="appStore.locale"
        :lang-options="appStore.localeOptions"
        :show-tooltip="true"
        aria-label="切换语言"
        @change-lang="appStore.changeLocale"
      />
    </header>

    <main class="login-main">
      <section class="login-panel" aria-labelledby="login-title">
        <h1 id="login-title">{{ $t('system.title') }}</h1>
        <nav class="login-entries" aria-label="账号入口">
          <RouterLink
            v-for="entry in entries"
            :key="entry.value"
            :to="{ name: 'login', params: { module: entry.value }, query: route.query }"
            :aria-current="activeEntry === entry.value ? 'page' : undefined"
          >
            {{ entry.label }}
          </RouterLink>
        </nav>
        <Register v-if="activeEntry === 'register'" />
        <PwdLogin v-else :key="activeEntry" :mode="activeEntry === 'admin-login' ? 'admin' : 'user'" />
      </section>
    </main>
  </div>
</template>

<style scoped>
.login-screen {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
  background: var(--eams-chrome);
}

.login-tools {
  position: absolute;
  top: 16px;
  right: 20px;
  display: flex;
  gap: 8px;
}

.login-main {
  display: grid;
  flex: 1;
  place-items: center;
  padding: 72px 16px;
}

.login-panel {
  width: min(100%, 400px);
  padding: clamp(20px, 5vw, 32px);
  border: 1px solid var(--eams-border);
  border-radius: 8px;
  background: var(--eams-surface);
}

.login-panel h1 {
  margin: 0 0 24px;
  color: var(--eams-heading);
  font-size: clamp(16px, 3.6vw, 19px);
  font-weight: 600;
  line-height: 1.5;
}

.login-entries {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 4px;
  margin-bottom: 20px;
  border-bottom: 1px solid var(--eams-border);
}

.login-entries a {
  padding: 10px 2px;
  border-bottom: 2px solid transparent;
  color: var(--eams-muted);
  font-size: 14px;
  text-align: center;
}

.login-entries a:hover,
.login-entries a[aria-current='page'] {
  color: var(--eams-heading);
}

.login-entries a[aria-current='page'] {
  border-color: rgb(var(--primary-color));
  font-weight: 600;
}
</style>
