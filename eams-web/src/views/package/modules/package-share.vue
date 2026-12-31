<script setup lang="ts">
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import type { CoursePackage } from '@/service/api';

defineOptions({ name: 'PackageShare' });

const props = defineProps<{ packageData: CoursePackage }>();
const emit = defineEmits<{ close: [] }>();
const router = useRouter();

const shareUrl = computed(() => {
  // 用公开页面的路由生成当前站点的地址，链接不携带登录信息。
  const route = router.resolve({ name: 'shop', params: { id: String(props.packageData.id) } });
  return new URL(route.href, window.location.href).href;
});

function handleVisible(show: boolean) {
  if (!show) emit('close');
}

async function copyLink() {
  if (!navigator.clipboard) {
    window.$message?.info('请选中公开链接手动复制');
    return;
  }
  try {
    await navigator.clipboard.writeText(shareUrl.value);
    window.$message?.success('公开链接已复制');
  } catch {
    window.$message?.info('请选中公开链接手动复制');
  }
}
</script>

<template>
  <NModal :show="true" preset="card" title="分享套餐" class="w-520px max-w-95vw" @update:show="handleVisible">
    <p class="mb-12px break-words">{{ packageData.packageName }}</p>
    <NInput :value="shareUrl" :input-props="{ 'aria-label': '公开套餐链接' }" readonly />
    <p class="mt-8px text-14px" style="color: var(--eams-muted)">套餐下架后，访客将无法打开此链接。</p>
    <template #footer>
      <NSpace justify="end">
        <NButton tag="a" :href="shareUrl" target="_blank" rel="noopener noreferrer">打开学员页</NButton>
        <NButton type="primary" @click="copyLink">复制链接</NButton>
      </NSpace>
    </template>
  </NModal>
</template>
