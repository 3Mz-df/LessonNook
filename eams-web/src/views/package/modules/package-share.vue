<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue';
import type { CoursePackage } from '@/service/api';
import { fetchCatalogPackage } from '@/service/api/catalog';
import type { CatalogPackageDetail } from '@/service/api/catalog';
import PublicShareLink from '@/components/common/public-share-link.vue';

defineOptions({ name: 'PackageShare' });

const props = defineProps<{ packageData: CoursePackage }>();
const emit = defineEmits<{ close: [] }>();

const request = new AbortController();
const catalogDetail = shallowRef<CatalogPackageDetail | null>(null);
const loading = ref(false);
const loadError = ref('');
const canShare = computed(() => Boolean(catalogDetail.value?.courses.length));

async function checkPublicPage() {
  if (loading.value) return;
  loading.value = true;
  loadError.value = '';
  catalogDetail.value = null;
  try {
    // 通过访客接口确认公开目录可用，后台的上架状态不足以证明页面上已有课程。
    const result = await fetchCatalogPackage(String(props.packageData.id), request.signal);
    if (request.signal.aborted) return;
    if (result.error === null) catalogDetail.value = result.data;
    else loadError.value = result.error;
  } finally {
    loading.value = false;
  }
}

function handleVisible(show: boolean) {
  if (!show) emit('close');
}

onMounted(checkPublicPage);
onBeforeUnmount(() => request.abort());
</script>

<template>
  <NModal :show="true" preset="card" title="分享套餐" class="w-520px max-w-95vw" @update:show="handleVisible">
    <p class="mb-12px break-words text-16px font-600">
      {{ catalogDetail?.packageInfo.packageName ?? packageData.packageName }}
    </p>
    <p v-if="loading" role="status" class="text-14px">正在检查学员页…</p>
    <NAlert v-else-if="loadError" type="warning">
      {{ loadError }}
      <NButton text type="primary" @click="checkPublicPage">重试</NButton>
    </NAlert>
    <NAlert v-else-if="catalogDetail && !canShare" type="warning">
      学员页暂无可见课程。请先上架套餐内的课程，再刷新检查。
      <NButton text type="primary" @click="checkPublicPage">刷新</NButton>
    </NAlert>
    <template v-else-if="canShare">
      <p class="mb-2 text-14px" style="color: var(--eams-muted)">
        学员页已公开，包含 {{ catalogDetail?.courses.length }} 门课。
      </p>
      <PublicShareLink :to="{ name: 'shop', params: { id: packageData.id } }" open-label="打开学员页" />
    </template>
  </NModal>
</template>
