<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue';
import { fetchDeletePackage, fetchOffShelfPackage, fetchPackageCourses, fetchPublishPackage } from '@/service/api';
import type { Course, CoursePackage } from '@/service/api';
import { isPublishedCourse } from './shared';

defineOptions({ name: 'PackageAction' });

const props = defineProps<{ packageData: CoursePackage; action: 'publish' | 'offShelf' | 'delete' }>();
const emit = defineEmits<{ close: []; finished: [success: boolean] }>();
const submitting = ref(false);
const request = new AbortController();
const linkedCourses = shallowRef<Course[] | null>(null);
const checking = ref(false);
const checkError = ref('');
const isPublishing = computed(() => props.action === 'publish');
const publicCourses = computed(() => linkedCourses.value?.filter(isPublishedCourse) ?? []);
const hiddenCourseCount = computed(() => (linkedCourses.value?.length ?? 0) - publicCourses.value.length);
const canSubmit = computed(() => !submitting.value && (!isPublishing.value || publicCourses.value.length > 0));
const actionInfo = computed(
  () =>
    ({
      publish: {
        title: '上架前检查',
        text: '上架',
        type: 'primary' as const,
        description: props.packageData.price === 0 ? '学员登录后可以免费领取。' : '可以公开展示和试看，暂未开通购买。'
      },
      offShelf: {
        title: '下架套餐',
        text: '下架',
        type: 'warning' as const,
        description: '公开链接会失效，已领取的学员仍可学习其中未下架的课程。'
      },
      delete: {
        title: '删除套餐',
        text: '删除',
        type: 'error' as const,
        description: '删除后无法恢复，请确认套餐资料已不再需要。'
      }
    })[props.action]
);
const requests = { publish: fetchPublishPackage, offShelf: fetchOffShelfPackage, delete: fetchDeletePackage };

function close() {
  if (!submitting.value) emit('close');
}

function handleVisible(show: boolean) {
  if (!show) close();
}

async function checkCourses() {
  if (!isPublishing.value || checking.value) return;
  linkedCourses.value = null;
  checkError.value = '';
  checking.value = true;
  try {
    const result = await fetchPackageCourses(props.packageData.id, request.signal);
    if (request.signal.aborted) return;
    if (result.error === null) linkedCourses.value = result.data;
    else checkError.value = '暂时无法检查课程状态。';
  } finally {
    checking.value = false;
  }
}

async function submit() {
  if (!canSubmit.value) return;
  submitting.value = true;
  try {
    // 请求使用数据库中的套餐ID；提交期间阻止重复操作和关闭确认框。
    const result = await requests[props.action](props.packageData.id);
    if (result.error === null) window.$message?.success(`套餐已${actionInfo.value.text}`);
    // 请求封装统一显示失败提示；成功或失败后均刷新，读取后端的最新状态。
    emit('finished', result.error === null);
  } finally {
    submitting.value = false;
  }
}

onMounted(checkCourses);
onBeforeUnmount(() => request.abort());
</script>

<template>
  <NModal
    :show="true"
    preset="card"
    :title="actionInfo.title"
    class="w-480px max-w-95vw"
    :mask-closable="!submitting"
    :close-on-esc="!submitting"
    :closable="!submitting"
    @update:show="handleVisible"
  >
    <p v-if="isPublishing" class="break-words text-16px font-600">{{ packageData.packageName }}</p>
    <p v-else class="break-words leading-7">确定{{ actionInfo.text }}套餐「{{ packageData.packageName }}」吗？</p>
    <p class="mt-8px text-14px" style="color: var(--eams-muted)">{{ actionInfo.description }}</p>
    <div v-if="isPublishing" class="mt-4">
      <p v-if="checking" role="status" class="text-14px">正在检查课程…</p>
      <NAlert v-else-if="checkError" type="warning">
        {{ checkError }}
        <NButton text type="primary" @click="checkCourses">重试</NButton>
      </NAlert>
      <NAlert v-else-if="linkedCourses && !publicCourses.length" type="warning">
        {{
          linkedCourses.length
            ? '套餐内还没有上架的课程，请先在课程管理上架至少一门课。'
            : '请先编辑套餐，添加至少一门已上架课程。'
        }}
      </NAlert>
      <template v-else-if="publicCourses.length">
        <h3 class="mb-2 text-14px font-600">学员页将显示 {{ publicCourses.length }} 门课</h3>
        <ul class="max-h-144px list-disc overflow-auto pl-20px text-14px leading-7">
          <li v-for="course in publicCourses" :key="course.id" class="break-words">{{ course.courseName }}</li>
        </ul>
        <p v-if="hiddenCourseCount" class="mt-2 text-13px" style="color: var(--eams-muted)">
          {{ hiddenCourseCount }} 门未上架课程暂不公开。
        </p>
      </template>
    </div>
    <template #footer>
      <NSpace justify="end">
        <NButton :disabled="submitting" @click="close">取消</NButton>
        <NButton :type="actionInfo.type" :loading="submitting" :disabled="!canSubmit" @click="submit">
          确认{{ actionInfo.text }}
        </NButton>
      </NSpace>
    </template>
  </NModal>
</template>
