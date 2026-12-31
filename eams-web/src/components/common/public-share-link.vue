<script setup lang="ts">
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import type { RouteLocationRaw } from 'vue-router';

defineOptions({ name: 'PublicShareLink' });

const props = defineProps<{ to: RouteLocationRaw; openLabel: string }>();
const router = useRouter();
const shareUrl = computed(() => new URL(router.resolve(props.to).href, window.location.href).href);

async function copyLink() {
  try {
    await navigator.clipboard.writeText(shareUrl.value);
    window.$message?.success('公开链接已复制');
  } catch {
    window.$message?.info('请选中链接手动复制');
  }
}
</script>

<template>
  <div class="flex flex-col gap-12px">
    <NInput :value="shareUrl" :input-props="{ 'aria-label': '公开链接' }" readonly />
    <NSpace justify="end">
      <NButton tag="a" :href="shareUrl" target="_blank" rel="noopener noreferrer">{{ openLabel }}</NButton>
      <NButton type="primary" @click="copyLink">复制链接</NButton>
    </NSpace>
  </div>
</template>
