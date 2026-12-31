<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import { useAuthStore } from '@/store/modules/auth';

defineOptions({ name: 'CatalogEnrollmentAction' });

defineProps<{
  courseId: number;
  free: boolean;
  enrolled: boolean;
  loading?: boolean;
  saving?: boolean;
  disabled?: boolean;
}>();
const emit = defineEmits<{ claim: [] }>();
const auth = useAuthStore();
const route = useRoute();
const loginToClaim = computed(() => ({ path: '/login', query: { redirect: route.fullPath } }));

function handleClaim() {
  emit('claim');
}
</script>

<template>
  <div class="enrollment-action">
    <template v-if="enrolled">
      <span class="enrolled-label">已领取</span>
      <RouterLink class="enrollment-link" :to="{ name: 'learning', params: { courseId } }">去学习 →</RouterLink>
    </template>
    <span v-else-if="loading" class="enrollment-note" role="status">查询领取状态…</span>
    <span v-else-if="!free" class="enrollment-note">暂未开放购买</span>
    <RouterLink v-else-if="!auth.isLogin" class="enrollment-link" :to="loginToClaim">登录后领取</RouterLink>
    <NButton v-else-if="auth.canLearn" type="primary" :loading="saving" :disabled="disabled" @click="handleClaim">
      免费领取
    </NButton>
  </div>
</template>

<style scoped>
.enrollment-action {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.enrollment-link {
  border-radius: 6px;
  padding: 8px 12px;
  background: var(--catalog-active-bg);
  color: var(--catalog-accent);
  font-weight: 650;
}
.enrollment-link:focus-visible {
  outline: 2px solid var(--catalog-accent);
  outline-offset: 2px;
}
.enrollment-note {
  color: var(--catalog-muted);
  font-size: 13px;
}
.enrolled-label {
  color: var(--catalog-accent);
  font-size: 13px;
}
</style>
