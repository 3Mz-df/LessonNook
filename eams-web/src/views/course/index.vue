<script setup lang="ts">
import { computed, h, onMounted, reactive, ref, shallowRef } from 'vue';
import { NButton, NSpace, NTag, NTooltip } from 'naive-ui';
import type { DataTableColumns, FormInst, FormRules } from 'naive-ui';
import { displayText, formatDateTime } from '@/utils/eams';
import {
  fetchAddCourse,
  fetchCourseDetail,
  fetchCoursePage,
  fetchDeleteCourse,
  fetchOffShelfCourse,
  fetchPublishCourse,
  fetchReleaseCourseModeration,
  fetchUpdateCourse
} from '@/service/api';
import type { Course } from '@/service/api';
import { useAuthStore } from '@/store/modules/auth';
import CourseLessonManager from './modules/course-lesson-manager.vue';
import CreatorProfileEditor from './modules/creator-profile-editor.vue';

defineOptions({ name: 'Course' });

const authStore = useAuthStore();
const isCreator = computed(() => authStore.userInfo.roles.includes('CREATOR'));
const isAdmin = computed(() => authStore.userInfo.roles.includes('ADMIN'));
const courses = shallowRef<Course[]>([]);
const loading = ref(false);
const loadError = ref('');
const filters = reactive({ keyword: '', status: null as number | null });
const detailCourse = shallowRef<Course | null>(null);
const detailLoadingId = ref<number | null>(null);
const showEditor = ref(false);
const showProfile = ref(false);
const lessonCourse = shallowRef<Course | null>(null);
const editingCourse = shallowRef<Course | null>(null);
const editLoadingId = ref<number | null>(null);
type CourseStatusAction = 'publish' | 'offShelf' | 'moderate' | 'release';
const statusTarget = shallowRef<{ course: Course; action: CourseStatusAction } | null>(null);
const statusSaving = ref(false);
const moderationReason = ref('');
const statusRequests = {
  publish: fetchPublishCourse,
  offShelf: fetchOffShelfCourse,
  release: fetchReleaseCourseModeration
};
const statusDescription: Record<CourseStatusAction, string> = {
  publish: '课程上架后，加入已上架套餐才会出现在公开目录。',
  offShelf: '主动下架后，可以自行再次上架。',
  moderate: '创作者可以查看原因并修改课程，解除限制前不能自行上架。',
  release: '课程仍保持下架，创作者可自行确认并重新上架。'
};
const deleteTarget = shallowRef<Course | null>(null);
const deleting = ref(false);
const saving = ref(false);
const formRef = ref<FormInst | null>(null);
const emptyForm = { courseName: '', description: '', audience: '', learningObjectives: '' };
const form = reactive({ ...emptyForm });
const actionBlocked = computed(
  () =>
    detailLoadingId.value !== null ||
    editLoadingId.value !== null ||
    detailCourse.value !== null ||
    showEditor.value ||
    showProfile.value ||
    (isCreator.value && lessonCourse.value !== null) ||
    statusTarget.value !== null ||
    deleteTarget.value !== null ||
    saving.value ||
    deleting.value ||
    statusSaving.value
);
let requestVersion = 0;
const pagination = reactive({
  page: 1,
  pageSize: 10,
  itemCount: 0,
  showSizePicker: true,
  pageSizes: [10, 20, 50, 100]
});
const statusOptions = [
  { label: '草稿', value: 0 },
  { label: '上架', value: 1 },
  { label: '下架', value: 2 }
];
const rules: FormRules = {
  courseName: [
    { required: true, whitespace: true, message: '请输入课程名称', trigger: ['input', 'blur'] },
    { max: 100, message: '课程名称不能超过 100 个字符', trigger: 'blur' }
  ],
  description: { max: 1000, message: '课程简介不能超过 1000 个字符', trigger: 'blur' },
  audience: { max: 160, message: '适合人群不能超过 160 个字符', trigger: 'blur' },
  learningObjectives: { max: 600, message: '学习目标不能超过 600 个字符', trigger: 'blur' }
};
const columns: DataTableColumns<Course> = [
  {
    title: '序号',
    key: 'rowNumber',
    width: 80,
    // 根据当前分页位置编号，筛选后从第一页重新计算。
    render: (_row, index) => (pagination.page - 1) * pagination.pageSize + index + 1
  },
  { title: '课程名称', key: 'courseName', width: 220, ellipsis: { tooltip: true } },
  {
    title: '课程简介',
    key: 'description',
    minWidth: 240,
    ellipsis: { tooltip: true },
    render: row => displayText(row.description)
  },
  {
    title: '状态',
    key: 'status',
    width: 100,
    render: row =>
      h(NTag, { size: 'small', bordered: false, type: statusTagType(row) }, { default: () => courseStatus(row) })
  },
  { title: '创建时间', key: 'createTime', width: 180, render: row => formatDateTime(row.createTime) },
  { title: '更新时间', key: 'updateTime', width: 180, render: row => formatDateTime(row.updateTime) },
  {
    title: '操作',
    key: 'actions',
    width: 280,
    fixed: 'right',
    render: row =>
      h(
        NSpace,
        { size: 4, wrap: false },
        {
          default: () => [
            h(
              NButton,
              {
                size: 'small',
                quaternary: true,
                type: 'primary',
                loading: detailLoadingId.value === row.id,
                disabled: actionBlocked.value || loading.value,
                onClick: () => openDetail(row.id)
              },
              { default: () => '详情' }
            ),
            ...(isCreator.value
              ? [
                  h(
                    NButton,
                    {
                      size: 'small',
                      quaternary: true,
                      type: 'primary',
                      loading: editLoadingId.value === row.id,
                      disabled: actionBlocked.value || loading.value,
                      onClick: () => openEdit(row.id)
                    },
                    { default: () => '编辑' }
                  ),
                  h(
                    NButton,
                    {
                      size: 'small',
                      quaternary: true,
                      type: 'primary',
                      disabled: actionBlocked.value || loading.value,
                      onClick: () => (lessonCourse.value = row)
                    },
                    { default: () => '课程工作区' }
                  )
                ]
              : []),
            renderStatusButton(row),
            ...(isCreator.value
              ? [
                  h(
                    NTooltip,
                    {},
                    {
                      trigger: () =>
                        h('span', { class: 'inline-flex' }, [
                          h(
                            NButton,
                            {
                              size: 'small',
                              quaternary: true,
                              type: 'error',
                              disabled:
                                actionBlocked.value ||
                                loading.value ||
                                Boolean(row.moderationReason) ||
                                ![0, 2].includes(row.status),
                              onClick: () => confirmDelete(row)
                            },
                            { default: () => '删除' }
                          )
                        ]),
                      default: () => {
                        if (row.moderationReason) return '解除发布限制后才能删除';
                        return row.status === 1 ? '请先下架课程，再进行删除' : '删除课程后无法恢复';
                      }
                    }
                  )
                ]
              : [])
          ]
        }
      )
  }
];

function courseStatus(course: Course) {
  if (course.moderationReason) return '平台下架';
  return ({ 0: '草稿', 1: '上架', 2: '下架' } as Record<number, string>)[course.status] ?? String(course.status);
}

function statusTagType(course: Course) {
  if (course.moderationReason) return 'warning';
  return course.status === 1 ? 'success' : 'default';
}

function statusActionFor(course: Course): CourseStatusAction | null {
  if (isAdmin.value) {
    if (course.moderationReason) return 'release';
    return [1, 2].includes(course.status) ? 'moderate' : null;
  }
  if (!isCreator.value || course.moderationReason) return null;
  if (course.status === 1) return 'offShelf';
  return [0, 2].includes(course.status) ? 'publish' : null;
}

function statusActionLabel(action: CourseStatusAction, course: Course) {
  const labels = { publish: '上架', offShelf: '下架', moderate: '平台下架', release: '解除限制' };
  return action === 'moderate' && course.status === 2 ? '限制发布' : labels[action];
}

function renderStatusButton(course: Course) {
  const action = statusActionFor(course);
  if (!action) return null;
  return h(
    NButton,
    {
      size: 'small',
      quaternary: true,
      type: action === 'publish' || action === 'release' ? 'success' : 'warning',
      disabled: actionBlocked.value || loading.value,
      onClick: () => confirmStatus(course)
    },
    { default: () => statusActionLabel(action, course) }
  );
}

function rowKey(row: Course) {
  return row.id;
}

async function loadCourses() {
  const version = ++requestVersion;
  loading.value = true;
  try {
    const result = await fetchCoursePage({
      pageNum: pagination.page,
      pageSize: pagination.pageSize,
      keyword: filters.keyword.trim() || undefined,
      status: filters.status ?? undefined
    });
    // 操作后的刷新优先，较早发出的列表请求不能覆盖最新结果。
    if (version !== requestVersion) return;
    if (result.error !== null) {
      loadError.value = result.error;
      return;
    }
    loadError.value = '';
    pagination.itemCount = result.data.total;
    const lastPage = Math.max(1, Math.ceil(result.data.total / pagination.pageSize));
    if (pagination.page > lastPage) {
      pagination.page = lastPage;
      await loadCourses();
      return;
    }
    courses.value = result.data.list;
  } finally {
    if (version === requestVersion) loading.value = false;
  }
}

function openAdd() {
  if (actionBlocked.value) return;
  editingCourse.value = null;
  Object.assign(form, emptyForm);
  formRef.value?.restoreValidation();
  showEditor.value = true;
}

function closeEditor() {
  if (!saving.value) showEditor.value = false;
}

function handleModalChange(show: boolean) {
  if (!show) closeEditor();
}

async function openEdit(id: number) {
  if (actionBlocked.value) return;
  editLoadingId.value = id;
  try {
    // 编辑前重新读取详情，表单使用独立副本，取消时不会改动列表。
    const result = await fetchCourseDetail(id);
    if (result.error !== null) return;
    editingCourse.value = result.data;
    Object.assign(form, {
      courseName: result.data.courseName,
      description: result.data.description ?? '',
      audience: result.data.audience ?? '',
      learningObjectives: result.data.learningObjectives ?? ''
    });
    formRef.value?.restoreValidation();
    showEditor.value = true;
  } finally {
    editLoadingId.value = null;
  }
}

async function openDetail(id: number) {
  if (actionBlocked.value) return;
  detailLoadingId.value = id;
  try {
    // 每次打开都按 ID 查询最新详情，避免直接使用列表里的旧数据。
    const result = await fetchCourseDetail(id);
    if (result.error !== null) return;
    detailCourse.value = result.data;
  } finally {
    detailLoadingId.value = null;
  }
}

function closeDetail() {
  detailCourse.value = null;
}

function handleDetailVisible(show: boolean) {
  if (!show) closeDetail();
}

function search() {
  pagination.page = 1;
  void loadCourses();
}

function resetFilters() {
  Object.assign(filters, { keyword: '', status: null });
  search();
}

function changePage(page: number) {
  pagination.page = page;
  void loadCourses();
}

function changePageSize(size: number) {
  pagination.pageSize = size;
  search();
}

async function saveCourse() {
  if (saving.value) return;
  saving.value = true;
  try {
    form.courseName = form.courseName.trim();
    try {
      await formRef.value?.validate();
    } catch {
      return;
    }
    const data = {
      courseName: form.courseName,
      description: form.description.trim(),
      audience: form.audience.trim(),
      learningObjectives: form.learningObjectives.trim()
    };
    const result = editingCourse.value
      ? await fetchUpdateCourse({ ...data, id: editingCourse.value.id })
      : await fetchAddCourse(data);
    if (result.error !== null) return;
    const createdId = typeof result.data === 'number' ? result.data : null;
    window.$message?.success(createdId ? '课程草稿已保存' : '课程修改成功');
    showEditor.value = false;
    if (!editingCourse.value) {
      // 新课程以草稿保存，清除筛选后回到第一页，便于立即查看。
      Object.assign(filters, { keyword: '', status: null });
      pagination.page = 1;
    }
    await loadCourses();
    if (createdId && isCreator.value) {
      const created = courses.value.find(course => course.id === createdId);
      if (created) lessonCourse.value = created;
    }
  } finally {
    saving.value = false;
  }
}

function openProfile() {
  if (isCreator.value && !actionBlocked.value) showProfile.value = true;
}

function closeProfile() {
  showProfile.value = false;
}

function closeWorkspace() {
  lessonCourse.value = null;
}

async function refreshPublishedCourse() {
  const id = lessonCourse.value?.id;
  if (!id) return;
  const [result] = await Promise.all([fetchCourseDetail(id), loadCourses()]);
  if (result.error === null && lessonCourse.value?.id === id) lessonCourse.value = result.data;
}

function confirmStatus(course: Course) {
  const action = statusActionFor(course);
  if (actionBlocked.value || loading.value || !action) return;
  moderationReason.value = '';
  statusTarget.value = { course, action };
}

function closeStatus() {
  if (!statusSaving.value) statusTarget.value = null;
}

function handleStatusVisible(show: boolean) {
  if (!show) closeStatus();
}

async function changeStatus() {
  const target = statusTarget.value;
  if (statusSaving.value || !target) return;
  const { action, course } = target;
  const reason = moderationReason.value.trim();
  if (action === 'moderate' && !reason) return;
  statusSaving.value = true;
  try {
    const result =
      action === 'moderate' ? await fetchOffShelfCourse(course.id, reason) : await statusRequests[action](course.id);
    if (result.error === null) {
      const messages = {
        publish: '课程已上架',
        offShelf: '课程已下架',
        moderate: '已限制课程发布',
        release: '已解除发布限制'
      };
      window.$message?.success(messages[action]);
      statusTarget.value = null;
    }
    // 状态可能在另一端被修改，提交后重新读取列表。
    await loadCourses();
  } finally {
    statusSaving.value = false;
  }
}

function confirmDelete(course: Course) {
  if (actionBlocked.value || course.moderationReason || ![0, 2].includes(course.status)) return;
  deleteTarget.value = course;
}

function closeDelete() {
  if (!deleting.value) deleteTarget.value = null;
}

function handleDeleteVisible(show: boolean) {
  if (!show) closeDelete();
}

async function removeCourse() {
  if (deleting.value || !deleteTarget.value) return;
  deleting.value = true;
  try {
    // 请求使用真实ID，页面序号只负责显示。
    const result = await fetchDeleteCourse(deleteTarget.value.id);
    if (result.error === null) window.$message?.success('课程已删除');
    deleteTarget.value = null;
    // 保留筛选，最后一页删空时由列表加载逻辑自动回到有效页码。
    await loadCourses();
  } finally {
    deleting.value = false;
  }
}

onMounted(loadCourses);
</script>

<template>
  <div class="flex-col-stretch gap-16px">
    <NCard title="课程管理" :bordered="false" class="card-wrapper">
      <template #header-extra>
        <NSpace>
          <NButton :loading="loading" @click="loadCourses">刷新</NButton>
          <NButton v-if="isCreator" :disabled="actionBlocked || loading" @click="openProfile">作者主页</NButton>
          <NButton v-if="isCreator" type="primary" :disabled="actionBlocked || loading" @click="openAdd">
            新增课程
          </NButton>
        </NSpace>
      </template>
      <div class="mb-16px flex flex-wrap items-center gap-12px">
        <NInput
          v-model:value="filters.keyword"
          placeholder="搜索课程名称"
          aria-label="课程名称关键词"
          :maxlength="100"
          clearable
          class="w-260px max-w-full"
          @keyup.enter="search"
        />
        <NSelect
          v-model:value="filters.status"
          :options="statusOptions"
          clearable
          placeholder="全部状态"
          aria-label="课程状态筛选"
          class="w-140px"
        />
        <NButton type="primary" :loading="loading" @click="search">查询</NButton>
        <NButton :disabled="loading" @click="resetFilters">重置</NButton>
      </div>
      <p class="mb-16px text-14px text-gray-500">
        符合条件共 {{ pagination.itemCount }} 门课程，新建课程默认保存为草稿。
      </p>
      <NAlert v-if="loadError" type="error" :show-icon="false" class="mb-16px">{{ loadError }}</NAlert>
      <NDataTable
        remote
        :columns="columns"
        :data="courses"
        :loading="loading"
        :row-key="rowKey"
        :pagination="pagination"
        :scroll-x="1320"
        @update:page="changePage"
        @update:page-size="changePageSize"
      />
    </NCard>
    <CourseLessonManager
      v-if="isCreator && lessonCourse"
      :key="lessonCourse.id"
      :course="lessonCourse"
      @close="closeWorkspace"
      @published="refreshPublishedCourse"
    />
    <CreatorProfileEditor v-if="isCreator && showProfile" @close="closeProfile" />
    <NModal
      v-if="detailCourse"
      :show="true"
      preset="card"
      title="课程详情"
      class="w-620px max-w-95vw"
      content-style="max-height: 65vh; overflow-y: auto"
      @update:show="handleDetailVisible"
    >
      <NDescriptions bordered :column="1" label-placement="left">
        <NDescriptionsItem label="课程 ID">{{ detailCourse.id }}</NDescriptionsItem>
        <NDescriptionsItem label="课程名称">
          <span class="break-all">{{ detailCourse.courseName }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem label="状态">
          <NTag size="small" :bordered="false" :type="statusTagType(detailCourse)">
            {{ courseStatus(detailCourse) }}
          </NTag>
        </NDescriptionsItem>
        <NDescriptionsItem v-if="detailCourse.moderationReason" label="下架原因">
          <span class="whitespace-pre-wrap break-words">{{ detailCourse.moderationReason }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem label="课程简介">
          <span class="whitespace-pre-wrap break-all">{{ displayText(detailCourse.description) }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem v-if="detailCourse.audience" label="适合人群">
          <span class="whitespace-pre-wrap break-words">{{ detailCourse.audience }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem v-if="detailCourse.learningObjectives" label="学习目标">
          <span class="whitespace-pre-wrap break-words">{{ detailCourse.learningObjectives }}</span>
        </NDescriptionsItem>
        <NDescriptionsItem label="创建时间">{{ formatDateTime(detailCourse.createTime) }}</NDescriptionsItem>
        <NDescriptionsItem label="更新时间">{{ formatDateTime(detailCourse.updateTime) }}</NDescriptionsItem>
      </NDescriptions>
      <template #footer>
        <NSpace justify="end">
          <NButton @click="closeDetail">关闭</NButton>
        </NSpace>
      </template>
    </NModal>
    <NModal
      :show="showEditor"
      preset="card"
      :title="editingCourse ? '编辑课程' : '新增课程'"
      class="w-580px max-w-95vw"
      :mask-closable="!saving"
      :close-on-esc="!saving"
      :closable="!saving"
      content-style="max-height: 65vh; overflow-y: auto"
      @update:show="handleModalChange"
    >
      <p v-if="editingCourse" class="mb-16px text-14px" style="color: var(--eams-muted)">
        课程 ID：{{ editingCourse.id }} · 当前状态：{{ courseStatus(editingCourse) }}
      </p>
      <NForm ref="formRef" :model="form" :rules="rules" :disabled="saving" label-placement="top">
        <NFormItem label="课程名称" path="courseName">
          <NInput v-model:value="form.courseName" placeholder="请输入课程名称" :maxlength="100" show-count />
        </NFormItem>
        <NFormItem label="课程简介" path="description">
          <NInput
            v-model:value="form.description"
            type="textarea"
            :placeholder="editingCourse ? '选填，留空将清空原有简介' : '请输入课程简介（选填）'"
            :maxlength="1000"
            show-count
            :autosize="{ minRows: 3, maxRows: 6 }"
          />
        </NFormItem>
        <NFormItem label="适合人群" path="audience">
          <NInput v-model:value="form.audience" placeholder="例如：第一次学习手机摄影的人（选填）" :maxlength="160" />
        </NFormItem>
        <NFormItem label="学习目标" path="learningObjectives">
          <NInput
            v-model:value="form.learningObjectives"
            type="textarea"
            placeholder="学员学完后能做到什么（选填）"
            :maxlength="600"
            :autosize="{ minRows: 2, maxRows: 5 }"
          />
        </NFormItem>
      </NForm>
      <template #footer>
        <NSpace justify="end">
          <NButton :disabled="saving" @click="closeEditor">取消</NButton>
          <NButton type="primary" :loading="saving" @click="saveCourse">
            {{ editingCourse ? '保存修改' : '保存草稿' }}
          </NButton>
        </NSpace>
      </template>
    </NModal>
    <NModal
      v-if="statusTarget"
      :show="true"
      preset="card"
      :title="statusActionLabel(statusTarget.action, statusTarget.course)"
      class="w-480px max-w-95vw"
      :mask-closable="!statusSaving"
      :close-on-esc="!statusSaving"
      :closable="!statusSaving"
      @update:show="handleStatusVisible"
    >
      <p class="break-words leading-7">{{ statusTarget.course.courseName }}</p>
      <p class="mt-8px text-14px" style="color: var(--eams-muted)">
        {{ statusDescription[statusTarget.action] }}
      </p>
      <div v-if="statusTarget.action === 'moderate'" class="mt-16px">
        <p class="mb-8px text-14px">下架原因</p>
        <NInput
          v-model:value="moderationReason"
          type="textarea"
          placeholder="说明需要整改的内容"
          :input-props="{ 'aria-label': '下架原因' }"
          :maxlength="200"
          :autosize="{ minRows: 3, maxRows: 6 }"
          :disabled="statusSaving"
          show-count
        />
      </div>
      <p v-if="statusTarget.action === 'release'" class="mt-12px whitespace-pre-wrap break-words text-14px">
        下架原因：{{ statusTarget.course.moderationReason }}
      </p>
      <template #footer>
        <NSpace justify="end">
          <NButton :disabled="statusSaving" @click="closeStatus">取消</NButton>
          <NButton
            :type="statusTarget.action === 'offShelf' || statusTarget.action === 'moderate' ? 'warning' : 'primary'"
            :loading="statusSaving"
            :disabled="statusTarget.action === 'moderate' && !moderationReason.trim()"
            @click="changeStatus"
          >
            确认{{ statusActionLabel(statusTarget.action, statusTarget.course) }}
          </NButton>
        </NSpace>
      </template>
    </NModal>
    <NModal
      v-if="deleteTarget"
      :show="true"
      preset="card"
      title="删除课程"
      class="w-480px max-w-95vw"
      :mask-closable="!deleting"
      :close-on-esc="!deleting"
      :closable="!deleting"
      @update:show="handleDeleteVisible"
    >
      <p class="break-all leading-7">确定删除课程「{{ deleteTarget.courseName }}」吗？</p>
      <p class="mt-8px text-14px" style="color: var(--eams-muted)">删除后无法恢复，请确认课程资料已不再需要。</p>
      <template #footer>
        <NSpace justify="end">
          <NButton :disabled="deleting" @click="closeDelete">取消</NButton>
          <NButton type="error" :loading="deleting" @click="removeCourse">确认删除</NButton>
        </NSpace>
      </template>
    </NModal>
  </div>
</template>
