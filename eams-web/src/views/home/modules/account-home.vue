<script setup lang="ts">
import { computed, onMounted, ref, shallowRef } from 'vue';
import { formatDateTime } from '@/utils/eams';
import {
  creatorApplicationStatusLabels,
  fetchMyCreatorApplication,
  submitCreatorApplication
} from '@/service/api/creator-application';
import type { CreatorApplication } from '@/service/api/creator-application';
import { useAuthStore } from '@/store/modules/auth';

defineOptions({ name: 'AccountHome' });

const authStore = useAuthStore();
const application = shallowRef<CreatorApplication | null>(null);
const loading = ref(false);
const submitting = ref(false);
const loaded = ref(false);
const loadError = ref('');
const reason = ref('');
const isCreator = computed(() => authStore.userInfo.roles.includes('CREATOR'));
const canApply = computed(() => !isCreator.value && loaded.value && application.value?.status !== 'PENDING');
const statusText = computed(() => {
  if (!application.value) return '未申请';
  if (application.value.status === 'APPROVED' && !isCreator.value) return '资格已撤销';
  return creatorApplicationStatusLabels[application.value.status];
});

async function refresh() {
  if (loading.value) return;
  loading.value = true;
  loadError.value = '';
  try {
    const [hasUser, result] = await Promise.all([authStore.refreshUserInfo(), fetchMyCreatorApplication()]);
    if (!hasUser || result.error !== null) {
      loadError.value = result.error ?? '无法更新账号身份';
      loaded.value = false;
      return;
    }
    application.value = result.data;
    loaded.value = true;
  } finally {
    loading.value = false;
  }
}

async function submit() {
  const input = reason.value.trim();
  if (!canApply.value || loading.value || submitting.value || !input) return;
  submitting.value = true;
  try {
    const result = await submitCreatorApplication(input);
    if (result.error !== null) return;
    reason.value = '';
    window.$message?.success('申请已提交');
    await refresh();
  } finally {
    submitting.value = false;
  }
}

onMounted(refresh);
</script>

<template>
  <div class="flex flex-col gap-16px">
    <NCard title="个人中心" :bordered="false" class="card-wrapper">
      <template #header-extra>
        <NButton :loading="loading" :disabled="submitting" @click="refresh">刷新状态</NButton>
      </template>
      <NSpace vertical :size="16">
        <NDescriptions bordered :column="1" label-placement="left">
          <NDescriptionsItem label="用户名">{{ authStore.userInfo.userName }}</NDescriptionsItem>
          <NDescriptionsItem label="当前身份">
            <NTag :type="isCreator ? 'success' : 'default'" size="small">{{ isCreator ? '创作者' : '学员' }}</NTag>
          </NDescriptionsItem>
        </NDescriptions>
        <NSpace>
          <RouterLink to="/courses"><NButton tag="span">浏览公开课程</NButton></RouterLink>
          <RouterLink to="/shop"><NButton tag="span">课程套餐</NButton></RouterLink>
          <RouterLink to="/learning"><NButton tag="span" type="primary">我的课程</NButton></RouterLink>
          <RouterLink v-if="isCreator" :to="{ name: 'course' }">
            <NButton tag="span" type="primary">进入创作者工作台</NButton>
          </RouterLink>
        </NSpace>
      </NSpace>
    </NCard>

    <NCard title="创作者申请" :bordered="false" class="card-wrapper">
      <NSpin :show="loading">
        <NAlert v-if="loadError" type="error">{{ loadError }}</NAlert>
        <NSpace v-else-if="loaded" vertical :size="16">
          <NDescriptions v-if="application || !isCreator" bordered :column="1" label-placement="left">
            <NDescriptionsItem label="申请状态">{{ statusText }}</NDescriptionsItem>
            <NDescriptionsItem v-if="application" label="提交时间">
              {{ formatDateTime(application.submittedAt) }}
            </NDescriptionsItem>
            <NDescriptionsItem v-if="application?.reviewNote" label="审核意见">
              <span class="whitespace-pre-wrap break-words">{{ application.reviewNote }}</span>
            </NDescriptionsItem>
          </NDescriptions>
          <p v-else>创作者权限已开通</p>
          <NForm v-if="canApply" @submit.prevent="submit">
            <NFormItem label="申请理由">
              <NInput
                v-model:value="reason"
                type="textarea"
                :rows="3"
                :maxlength="500"
                :disabled="submitting"
                placeholder="你想分享什么课程？"
                show-count
              />
            </NFormItem>
            <NButton type="primary" attr-type="submit" :disabled="!reason.trim() || loading" :loading="submitting">
              {{ application ? '重新申请' : '申请成为创作者' }}
            </NButton>
          </NForm>
        </NSpace>
      </NSpin>
    </NCard>
  </div>
</template>
