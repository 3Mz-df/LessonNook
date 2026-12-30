<script setup lang="ts">
import { h, onMounted, reactive, ref, shallowRef } from 'vue';
import { NButton, NTag } from 'naive-ui';
import type { DataTableColumns } from 'naive-ui';
import { formatDateTime } from '@/utils/eams';
import {
  creatorApplicationStatusLabels as statusLabels,
  fetchCreatorApplicationPage,
  reviewCreatorApplication
} from '@/service/api/creator-application';
import type { CreatorApplication, CreatorApplicationStatus } from '@/service/api/creator-application';

defineOptions({ name: 'CreatorReview' });

const rows = shallowRef<CreatorApplication[]>([]);
const loading = ref(false);
const loadError = ref('');
const status = ref<CreatorApplicationStatus | null>('PENDING');
const pagination = reactive({ page: 1, pageSize: 10, itemCount: 0 });
const statusOptions = [
  { value: 'PENDING', label: statusLabels.PENDING },
  { value: 'APPROVED', label: statusLabels.APPROVED },
  { value: 'REJECTED', label: statusLabels.REJECTED }
];
const selected = shallowRef<CreatorApplication | null>(null);
const note = ref('');
const saving = ref(false);
const noteRequired = ref(false);
let requestVersion = 0;

const columns: DataTableColumns<CreatorApplication> = [
  { title: '用户名', key: 'username', minWidth: 125 },
  { title: '申请理由', key: 'reason', minWidth: 200, ellipsis: { tooltip: true } },
  {
    title: '申请状态',
    key: 'status',
    width: 105,
    render: row =>
      h(NTag, { size: 'small', type: row.status === 'PENDING' ? 'warning' : 'default' }, () => statusLabels[row.status])
  },
  { title: '提交时间', key: 'submittedAt', width: 180, render: row => formatDateTime(row.submittedAt) },
  {
    title: '操作',
    key: 'actions',
    width: 108,
    render: row =>
      h(
        NButton,
        {
          size: 'small',
          quaternary: true,
          type: 'primary',
          disabled: loading.value,
          onClick: () => open(row)
        },
        () => (row.status === 'PENDING' ? '审核' : '详情')
      )
  }
];

async function loadPage() {
  const version = ++requestVersion;
  loading.value = true;
  loadError.value = '';
  try {
    const result = await fetchCreatorApplicationPage(pagination.page, pagination.pageSize, status.value);
    if (version !== requestVersion) return;
    if (result.error !== null) {
      loadError.value = result.error;
      rows.value = [];
      pagination.itemCount = 0;
      return;
    }
    pagination.itemCount = result.data.total;
    const lastPage = Math.max(1, result.data.pages);
    if (pagination.page > lastPage) {
      pagination.page = lastPage;
      await loadPage();
      return;
    }
    rows.value = result.data.list;
  } finally {
    if (version === requestVersion) loading.value = false;
  }
}

function selectStatus(value: CreatorApplicationStatus | null) {
  status.value = value;
  pagination.page = 1;
  void loadPage();
}

function changePage(page: number) {
  pagination.page = page;
  void loadPage();
}

function open(row: CreatorApplication) {
  selected.value = row;
  note.value = row.reviewNote ?? '';
  noteRequired.value = false;
}

function close() {
  if (!saving.value) selected.value = null;
}

async function submit(approved: boolean) {
  if (!selected.value || selected.value.status !== 'PENDING' || saving.value) return;
  const content = note.value.trim();
  noteRequired.value = !approved && !content;
  if (noteRequired.value) return;
  saving.value = true;
  try {
    const result = await reviewCreatorApplication(selected.value.id, approved, content);
    if (result.error !== null) return;
    selected.value = null;
    window.$message?.success(approved ? '已开通创作者权限' : '已驳回申请');
    await loadPage();
  } finally {
    saving.value = false;
  }
}

function rowKey(row: CreatorApplication) {
  return row.id;
}

onMounted(loadPage);
</script>

<template>
  <NCard title="创作者审核" :bordered="false" class="card-wrapper">
    <template #header-extra><NButton :loading="loading" @click="loadPage">刷新</NButton></template>
    <NSelect
      :value="status"
      :options="statusOptions"
      clearable
      placeholder="全部状态"
      aria-label="申请状态筛选"
      class="mb-16px w-160px"
      @update:value="selectStatus"
    />
    <NAlert v-if="loadError" type="error" class="mb-16px">{{ loadError }}</NAlert>
    <NDataTable
      :columns="columns"
      :data="rows"
      :row-key="rowKey"
      :loading="loading"
      :pagination="pagination"
      :scroll-x="720"
      remote
      @update:page="changePage"
    />

    <NModal
      :show="selected !== null"
      preset="card"
      :title="selected?.status === 'PENDING' ? '审核申请' : '申请详情'"
      class="w-[min(520px,calc(100vw-32px))]"
      :mask-closable="!saving"
      :closable="!saving"
      @update:show="show => !show && close()"
    >
      <template v-if="selected">
        <NDescriptions bordered :column="1" label-placement="left">
          <NDescriptionsItem label="用户名">{{ selected.username }}</NDescriptionsItem>
          <NDescriptionsItem label="申请理由">
            <span class="whitespace-pre-wrap break-words">{{ selected.reason }}</span>
          </NDescriptionsItem>
          <NDescriptionsItem label="申请状态">{{ statusLabels[selected.status] }}</NDescriptionsItem>
          <NDescriptionsItem v-if="selected.reviewedAt" label="审核时间">
            {{ formatDateTime(selected.reviewedAt) }}
          </NDescriptionsItem>
          <NDescriptionsItem v-if="selected.status !== 'PENDING'" label="审核意见">
            <span class="whitespace-pre-wrap break-words">{{ selected.reviewNote || '—' }}</span>
          </NDescriptionsItem>
        </NDescriptions>
        <NFormItem
          v-if="selected.status === 'PENDING'"
          label="审核意见"
          :validation-status="noteRequired && !note.trim() ? 'error' : undefined"
          :feedback="noteRequired && !note.trim() ? '请填写驳回原因' : undefined"
          class="mt-16px"
        >
          <NInput v-model:value="note" type="textarea" placeholder="驳回时必填" :maxlength="300" :disabled="saving" />
        </NFormItem>
      </template>
      <template #footer>
        <NSpace justify="end">
          <NButton :disabled="saving" @click="close">关闭</NButton>
          <template v-if="selected?.status === 'PENDING'">
            <NButton type="error" secondary :disabled="saving" @click="submit(false)">驳回</NButton>
            <NButton type="primary" :loading="saving" @click="submit(true)">通过</NButton>
          </template>
        </NSpace>
      </template>
    </NModal>
  </NCard>
</template>
