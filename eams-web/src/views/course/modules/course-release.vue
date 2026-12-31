<script setup lang="ts">
import { computed, ref } from 'vue';
import type { Course } from '@/service/api';
import { fetchFreeCourseShare, publishFreeCourse } from '@/service/api/creator';
import { useRequestResource } from '@/hooks/common/use-request-resource';
import PublicShareLink from '@/components/common/public-share-link.vue';

defineOptions({ name: 'CourseRelease' });

const props = defineProps<{ course: Course; hasVideo: boolean }>();
const emit = defineEmits<{ close: []; published: [] }>();
const { data: packageId, loading, loadError, reload } = useRequestResource(() => props.course.id, fetchFreeCourseShare);
const publishing = ref(false);
const publishError = ref('');
const canPublish = computed(
  () => props.hasVideo && !props.course.moderationReason && !loading.value && !loadError.value
);

function updateVisible(show: boolean) {
  if (!show && !publishing.value) emit('close');
}

async function publish() {
  if (!canPublish.value || publishing.value || packageId.value) return;
  publishing.value = true;
  publishError.value = '';
  try {
    const result = await publishFreeCourse(props.course.id);
    if (result.error !== null) {
      publishError.value = result.error;
      return;
    }
    packageId.value = result.data;
    emit('published');
    window.$message?.success('免费课已发布');
  } finally {
    publishing.value = false;
  }
}
</script>

<template>
  <NModal
    :show="true"
    preset="card"
    title="发布与分享"
    class="w-520px max-w-95vw"
    :closable="!publishing"
    :close-on-esc="!publishing"
    :mask-closable="!publishing"
    @update:show="updateVisible"
  >
    <div class="flex flex-col gap-12px">
      <h3 class="break-words text-17px font-650">{{ course.courseName }}</h3>
      <p v-if="loading" role="status">正在查询免费入口…</p>
      <NAlert v-else-if="loadError" type="warning">
        {{ loadError }}
        <NButton text type="primary" @click="reload">重试</NButton>
      </NAlert>
      <template v-else-if="packageId">
        <NTag type="success" :bordered="false" class="self-start">已公开 · 免费</NTag>
        <p class="text-14px" style="color: var(--eams-muted)">学员打开课程链接后，登录即可领取。</p>
        <PublicShareLink :to="{ name: 'catalog-course', params: { courseId: course.id } }" open-label="查看公开课页" />
      </template>
      <template v-else>
        <NAlert v-if="course.moderationReason" type="warning">平台限制发布，请按下架原因整改。</NAlert>
        <NAlert v-else-if="!hasVideo" type="info">上传至少一个课节视频后就可以发布。</NAlert>
        <p style="color: var(--eams-muted)">
          发布后，学员可以通过这门课的链接免费领取。平台会复用可用的免费套餐，或为这门课建立一个免费入口。
        </p>
        <NAlert v-if="publishError" type="error">{{ publishError }}</NAlert>
        <NSpace justify="end">
          <NButton type="primary" :loading="publishing" :disabled="!canPublish" @click="publish">
            确认发布免费课
          </NButton>
        </NSpace>
      </template>
    </div>
  </NModal>
</template>
