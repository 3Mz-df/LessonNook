<script setup lang="ts">
import { fetchCreatorCourseInsights } from '@/service/api/creator';
import { useRequestResource } from '@/hooks/common/use-request-resource';

defineOptions({ name: 'CourseInsights' });

const props = defineProps<{ courseId: number; courseName: string }>();
const emit = defineEmits<{ close: [] }>();
const { data, loading, loadError, reload } = useRequestResource(() => props.courseId, fetchCreatorCourseInsights);

function updateVisible(show: boolean) {
  if (!show) emit('close');
}
</script>

<template>
  <NModal :show="true" preset="card" title="课程数据" class="w-490px max-w-95vw" @update:show="updateVisible">
    <h3 class="mb-12px break-words text-17px font-650">{{ courseName }}</h3>
    <p v-if="loading" role="status">加载中…</p>
    <NAlert v-else-if="loadError" type="warning">
      {{ loadError }}
      <NButton text type="primary" @click="reload">重试</NButton>
    </NAlert>
    <template v-else-if="data">
      <NDescriptions bordered :column="1" label-placement="left">
        <NDescriptionsItem label="已领取">{{ data.enrolledLearners }} 人</NDescriptionsItem>
        <NDescriptionsItem label="已看完">{{ data.completedLearners }} 人</NDescriptionsItem>
        <NDescriptionsItem label="当前视频课节">{{ data.lessonCount }} 节</NDescriptionsItem>
      </NDescriptions>
      <p class="mt-12px text-13px" style="color: var(--eams-muted)">看完所有当前有视频的课节才计为完课。</p>
    </template>
  </NModal>
</template>
