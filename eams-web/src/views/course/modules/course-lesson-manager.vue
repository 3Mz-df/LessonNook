<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue';
import {
  addCourseLesson,
  deleteCourseLesson,
  fetchCourseLessons,
  updateCourseLesson,
  uploadCourseLessonVideo
} from '@/service/api/lesson';
import type { CourseLesson } from '@/service/api/lesson';
import type { Course } from '@/service/api/types';
import CourseInsights from './course-insights.vue';
import CourseOwnerPreview from './course-owner-preview.vue';
import CourseRelease from './course-release.vue';

defineOptions({ name: 'CourseLessonManager' });

const props = defineProps<{ course: Course }>();
const emit = defineEmits<{ close: []; published: [] }>();

type LessonAction = { kind: 'edit'; lesson?: CourseLesson } | { kind: 'upload' | 'delete'; lesson: CourseLesson };
type WorkspacePanel = { kind: 'release' | 'insights' } | { kind: 'preview'; lesson: CourseLesson };

const maxVideoSize = 200 * 1024 * 1024;
const maxOrder = 2_147_483_647;
const lifecycle = new AbortController();
const lessons = shallowRef<CourseLesson[]>([]);
const action = shallowRef<LessonAction | null>(null);
const panel = shallowRef<WorkspacePanel | null>(null);
const video = shallowRef<File | null>(null);
const form = reactive({ title: '', sortOrder: 1 as number | null, previewEnabled: false });
const listError = ref('');
const actionError = ref('');
const loading = ref(false);
const working = ref(false);
const uploadProgress = ref(0);
let uploadRequest: AbortController | null = null;

const uploadedCount = computed(() => lessons.value.filter(lesson => lesson.videoUploaded).length);
const canCloseDrawer = computed(() => !action.value && !panel.value && !working.value);
const dialogTitle = computed(() => {
  switch (action.value?.kind) {
    case 'edit':
      return action.value.lesson ? '编辑课节' : '新增课节';
    case 'upload':
      return action.value.lesson.videoUploaded ? '更换视频' : '上传视频';
    case 'delete':
      return '删除课节';
    default:
      return '';
  }
});

async function loadLessons() {
  if (loading.value) return;
  loading.value = true;
  listError.value = '';
  try {
    const result = await fetchCourseLessons(props.course.id, lifecycle.signal);
    if (lifecycle.signal.aborted) return;
    if (result.error === null) lessons.value = result.data;
    else listError.value = result.error;
  } finally {
    loading.value = false;
  }
}

function closeDrawer(show: boolean) {
  if (!show && canCloseDrawer.value) emit('close');
}

function openPanel(kind: 'release' | 'insights') {
  if (canCloseDrawer.value) panel.value = { kind };
}

function openPrivatePreview(lesson: CourseLesson) {
  if (canCloseDrawer.value && lesson.videoUploaded) panel.value = { kind: 'preview', lesson };
}

function closePanel() {
  panel.value = null;
}

function notifyPublished() {
  emit('published');
}

function openEditor(lesson?: CourseLesson) {
  actionError.value = '';
  Object.assign(form, {
    title: lesson?.title ?? '',
    sortOrder: lesson?.sortOrder ?? Math.min(maxOrder, (lessons.value.at(-1)?.sortOrder ?? 0) + 1),
    previewEnabled: lesson?.previewEnabled ?? false
  });
  action.value = { kind: 'edit', lesson };
}

function openAction(kind: 'upload' | 'delete', lesson: CourseLesson) {
  actionError.value = '';
  video.value = null;
  uploadProgress.value = 0;
  action.value = { kind, lesson };
}

function closeAction(show = false) {
  if (!show && !working.value) action.value = null;
}

async function finishAction(message: string) {
  if (lifecycle.signal.aborted) return;
  action.value = null;
  window.$message?.success(message);
  await loadLessons();
}

async function saveLesson() {
  if (working.value || action.value?.kind !== 'edit') return;
  const { lesson } = action.value;
  const title = form.title.trim();
  const order = form.sortOrder;
  if (!title || title.length > 100) {
    actionError.value = '请输入 1 到 100 个字符的课节标题';
    return;
  }
  if (order === null || !Number.isInteger(order) || order < 1 || order > maxOrder) {
    actionError.value = '播放顺序必须是有效的正整数';
    return;
  }

  const data = { title, sortOrder: order, previewEnabled: form.previewEnabled };
  actionError.value = '';
  working.value = true;
  try {
    const result = lesson
      ? await updateCourseLesson(props.course.id, lesson.id, data, lifecycle.signal)
      : await addCourseLesson(props.course.id, data, lifecycle.signal);
    if (result.error !== null) actionError.value = result.error;
    else await finishAction(lesson ? '课节已保存' : '课节已新增');
  } finally {
    working.value = false;
  }
}

function selectVideo(event: Event) {
  const input = event.currentTarget as HTMLInputElement;
  const file = input.files?.[0] ?? null;
  actionError.value = '';
  video.value = null;
  if (!file) return;
  if (!file.name.toLowerCase().endsWith('.mp4') || file.size === 0 || file.size > maxVideoSize) {
    input.value = '';
    actionError.value = '请选择非空且不超过 200 MB 的 MP4 文件';
    return;
  }
  video.value = file;
}

async function uploadVideo() {
  const file = video.value;
  if (working.value || action.value?.kind !== 'upload' || !file) return;
  const { lesson } = action.value;
  const request = new AbortController();
  uploadRequest = request;
  uploadProgress.value = 0;
  actionError.value = '';
  working.value = true;
  try {
    const result = await uploadCourseLessonVideo(props.course.id, lesson.id, file, request.signal, percent => {
      if (!request.signal.aborted) uploadProgress.value = percent;
    });
    if (lifecycle.signal.aborted) return;
    if (request.signal.aborted) await loadLessons();
    else if (result.error !== null) actionError.value = result.error;
    else await finishAction(lesson.videoUploaded ? '视频已更换' : '视频已上传');
  } finally {
    uploadRequest = null;
    working.value = false;
  }
}

function cancelUpload() {
  if (!uploadRequest || uploadProgress.value >= 100) return;
  uploadRequest.abort();
  actionError.value = '上传已取消';
}

async function removeLesson() {
  if (working.value || action.value?.kind !== 'delete') return;
  const { lesson } = action.value;
  actionError.value = '';
  working.value = true;
  try {
    const result = await deleteCourseLesson(props.course.id, lesson.id, lifecycle.signal);
    if (result.error !== null) actionError.value = result.error;
    else await finishAction('课节已删除');
  } finally {
    working.value = false;
  }
}

onMounted(loadLessons);
onBeforeUnmount(() => {
  lifecycle.abort();
  uploadRequest?.abort();
});
</script>

<template>
  <NDrawer
    :show="true"
    width="min(680px, 100vw)"
    :mask-closable="canCloseDrawer"
    :close-on-esc="canCloseDrawer"
    @update:show="closeDrawer"
  >
    <NDrawerContent title="课程工作区" :closable="canCloseDrawer">
      <div class="lesson-heading">
        <div>
          <h2>{{ course.courseName }}</h2>
          <p v-if="!loading && !listError">共 {{ lessons.length }} 节 · {{ uploadedCount }} 个视频</p>
        </div>
        <NButton type="primary" :disabled="loading || working || !!listError" @click="openEditor()">新增课节</NButton>
      </div>

      <div class="course-workspace-actions">
        <NButton
          size="small"
          secondary
          type="primary"
          :disabled="loading || Boolean(listError)"
          @click="openPanel('release')"
        >
          发布与分享
        </NButton>
        <NButton size="small" @click="openPanel('insights')">查看课程数据</NButton>
      </div>

      <NSpin :show="loading" :aria-busy="loading">
        <NAlert v-if="listError" type="error">
          {{ listError }}
          <NButton text type="primary" @click="loadLessons">重试</NButton>
        </NAlert>
        <NEmpty v-else-if="!lessons.length && !loading" class="lesson-empty" description="暂无课节" />
        <ul v-else-if="lessons.length" class="lesson-list">
          <li v-for="lesson in lessons" :key="lesson.id" class="lesson-row">
            <div class="lesson-row-heading">
              <span class="lesson-order" :aria-label="`播放顺序 ${lesson.sortOrder}`">{{ lesson.sortOrder }}</span>
              <h3>{{ lesson.title }}</h3>
            </div>
            <div class="lesson-row-actions">
              <NSpace :size="6">
                <NTag size="small" :bordered="false" :type="lesson.videoUploaded ? 'success' : 'default'">
                  {{ lesson.videoUploaded ? '已上传视频' : '待上传视频' }}
                </NTag>
                <NTag size="small" :bordered="false" :type="lesson.previewEnabled ? 'info' : 'default'">
                  {{ lesson.previewEnabled ? '允许试看' : '不开放试看' }}
                </NTag>
              </NSpace>
              <NSpace :size="6">
                <NButton
                  size="small"
                  secondary
                  type="primary"
                  :disabled="loading"
                  @click="openAction('upload', lesson)"
                >
                  {{ lesson.videoUploaded ? '更换视频' : '上传视频' }}
                </NButton>
                <NButton
                  v-if="lesson.videoUploaded"
                  size="small"
                  :disabled="loading"
                  @click="openPrivatePreview(lesson)"
                >
                  私下预览
                </NButton>
                <NButton size="small" :disabled="loading" @click="openEditor(lesson)">编辑</NButton>
                <NButton size="small" quaternary type="error" :disabled="loading" @click="openAction('delete', lesson)">
                  删除
                </NButton>
              </NSpace>
            </div>
          </li>
        </ul>
      </NSpin>
    </NDrawerContent>
  </NDrawer>

  <CourseRelease
    v-if="panel?.kind === 'release'"
    :course="course"
    :has-video="uploadedCount > 0"
    @close="closePanel"
    @published="notifyPublished"
  />
  <CourseInsights
    v-else-if="panel?.kind === 'insights'"
    :course-id="course.id"
    :course-name="course.courseName"
    @close="closePanel"
  />
  <CourseOwnerPreview
    v-else-if="panel?.kind === 'preview'"
    :course-id="course.id"
    :lesson-id="panel.lesson.id"
    :title="panel.lesson.title"
    @close="closePanel"
  />

  <NModal
    v-if="action"
    :show="true"
    preset="card"
    :title="dialogTitle"
    class="w-460px max-w-95vw"
    :closable="!working"
    :close-on-esc="!working"
    :mask-closable="false"
    @update:show="closeAction"
  >
    <form v-if="action.kind === 'edit'" class="lesson-form" @submit.prevent="saveLesson">
      <label for="lesson-title">课节标题</label>
      <NInput v-model:value="form.title" :input-props="{ id: 'lesson-title' }" :maxlength="100" :disabled="working" />
      <label for="lesson-order">播放顺序</label>
      <NInputNumber
        v-model:value="form.sortOrder"
        :input-props="{ id: 'lesson-order' }"
        :min="1"
        :max="maxOrder"
        :disabled="working"
      />
      <NCheckbox v-model:checked="form.previewEnabled" :disabled="working">允许试看</NCheckbox>
      <p class="lesson-note">课程上架并上传视频后，开放的课节才能在套餐页试看。</p>
      <NAlert v-if="actionError" type="error">{{ actionError }}</NAlert>
      <NSpace justify="end">
        <NButton :disabled="working" @click="closeAction()">取消</NButton>
        <NButton type="primary" attr-type="submit" :loading="working">保存课节</NButton>
      </NSpace>
    </form>

    <form v-else-if="action.kind === 'upload'" class="lesson-form" @submit.prevent="uploadVideo">
      <p class="lesson-target">{{ action.lesson.title }}</p>
      <label for="lesson-video-file">选择 MP4 视频</label>
      <input
        id="lesson-video-file"
        class="lesson-file"
        type="file"
        accept=".mp4,video/mp4"
        :disabled="working"
        @change="selectVideo"
      />
      <p class="lesson-note">
        单个文件最大 200 MB。{{ action.lesson.videoUploaded ? '替换成功后旧视频将停止使用。' : '' }}
      </p>
      <div v-if="working" class="lesson-upload-progress" role="status">
        <NProgress type="line" :percentage="uploadProgress" />
        <p class="lesson-note">{{ uploadProgress === 100 ? '文件已发送，正在保存…' : '正在上传…' }}</p>
      </div>
      <NAlert v-if="actionError" type="error">{{ actionError }}</NAlert>
      <NSpace justify="end">
        <NButton v-if="working" :disabled="uploadProgress === 100" @click="cancelUpload">取消上传</NButton>
        <NButton v-else @click="closeAction()">取消</NButton>
        <NButton type="primary" attr-type="submit" :loading="working" :disabled="!video">开始上传</NButton>
      </NSpace>
    </form>

    <div v-else class="lesson-form">
      <p class="lesson-target">确定删除「{{ action.lesson.title }}」吗？</p>
      <p class="lesson-note">课节、视频及学员在本节的进度将一并清除。</p>
      <NAlert v-if="actionError" type="error">{{ actionError }}</NAlert>
      <NSpace justify="end">
        <NButton :disabled="working" @click="closeAction()">取消</NButton>
        <NButton type="error" :loading="working" @click="removeLesson">确认删除</NButton>
      </NSpace>
    </div>
  </NModal>
</template>

<style scoped>
.lesson-heading,
.lesson-row-actions,
.lesson-row-heading,
.course-workspace-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.lesson-heading,
.lesson-row-actions {
  justify-content: space-between;
}

.lesson-heading {
  margin-bottom: 14px;
}

.course-workspace-actions {
  margin-bottom: 18px;
  padding-block: 12px;
  border-block: 1px solid var(--eams-border);
}

.lesson-heading h2 {
  font-size: 19px;
  font-weight: 650;
  overflow-wrap: anywhere;
}

.lesson-heading p,
.lesson-note {
  margin-top: 3px;
  color: var(--eams-muted);
  font-size: 13px;
}

.lesson-empty {
  padding-block: 24px;
}

.lesson-list,
.lesson-form {
  display: grid;
  gap: 10px;
}

.lesson-row {
  display: grid;
  gap: 12px;
  padding: 12px;
  border: 1px solid var(--eams-border);
  border-radius: 8px;
  background: var(--eams-surface);
}

.lesson-row-heading {
  flex-wrap: nowrap;
}

.lesson-row h3,
.lesson-target {
  font-weight: 650;
  overflow-wrap: anywhere;
}

.lesson-order {
  min-width: 28px;
  padding: 2px 5px;
  border-radius: 4px;
  background: var(--eams-inset);
  color: var(--eams-muted);
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.lesson-file {
  min-width: 0;
  width: 100%;
  padding: 9px;
  border: 1px solid var(--eams-border);
  border-radius: 6px;
  background: var(--eams-inset);
}

.lesson-file::file-selector-button {
  margin-inline-end: 8px;
  padding: 4px 8px;
  border: 1px solid var(--eams-border);
  border-radius: 4px;
  background: var(--eams-surface);
  color: var(--eams-heading);
  cursor: pointer;
}
</style>
