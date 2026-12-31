<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue';
import { fetchCreatorProfile, saveCreatorProfile } from '@/service/api/creator';
import { useRequestResource } from '@/hooks/common/use-request-resource';
import PublicShareLink from '@/components/common/public-share-link.vue';

defineOptions({ name: 'CreatorProfileEditor' });

const emit = defineEmits<{ close: [] }>();
const { data, loading, loadError, reload } = useRequestResource(() => 'profile', loadProfile);
const input = reactive({ displayName: '', bio: '' });
const saving = ref(false);
const canSave = computed(() => Boolean(data.value && input.displayName.trim()) && !saving.value);

function loadProfile(_key: string, signal: AbortSignal) {
  return fetchCreatorProfile(signal);
}

function updateVisible(show: boolean) {
  if (!show && !saving.value) emit('close');
}

async function save() {
  if (!canSave.value) return;
  saving.value = true;
  try {
    const result = await saveCreatorProfile({ displayName: input.displayName.trim(), bio: input.bio.trim() });
    if (result.error === null) window.$message?.success('公开资料已保存');
  } finally {
    saving.value = false;
  }
}

watch(data, profile => {
  if (profile) Object.assign(input, { displayName: profile.displayName, bio: profile.bio });
});
</script>

<template>
  <NModal
    :show="true"
    preset="card"
    title="作者主页"
    class="w-560px max-w-95vw"
    :closable="!saving"
    :close-on-esc="!saving"
    :mask-closable="!saving"
    @update:show="updateVisible"
  >
    <p v-if="loading" role="status">正在读取公开资料…</p>
    <NAlert v-else-if="loadError" type="warning">
      {{ loadError }}
      <NButton text type="primary" @click="reload">重试</NButton>
    </NAlert>
    <template v-else-if="data">
      <NForm label-placement="top" :disabled="saving" @submit.prevent="save">
        <NFormItem label="公开名称">
          <NInput v-model:value="input.displayName" :maxlength="48" :input-props="{ 'aria-label': '公开名称' }" />
        </NFormItem>
        <NFormItem label="公开简介">
          <NInput
            v-model:value="input.bio"
            type="textarea"
            placeholder="简单介绍你擅长的内容"
            :maxlength="400"
            :input-props="{ 'aria-label': '公开简介' }"
            show-count
          />
        </NFormItem>
        <NButton type="primary" attr-type="submit" :loading="saving" :disabled="!canSave">保存公开资料</NButton>
      </NForm>
      <div class="mt-20px">
        <PublicShareLink :to="{ name: 'catalog-creator', params: { creatorId: data.id } }" open-label="查看作者页" />
      </div>
    </template>
  </NModal>
</template>
