<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, shallowRef } from 'vue';
import type { FormInst, FormRules } from 'naive-ui';
import { getPackagePriceError, packageStatusText } from '@/utils/eams';
import { fetchAddPackage, fetchCourseList, fetchPackageCourses, fetchUpdatePackage } from '@/service/api';
import type { Course, CoursePackage, PackageAddDTO } from '@/service/api';
import { canChangePackageCourses, hasCourseSelectionChanged, packageCourseLabel } from './shared';
import type { PackageEditNext } from './shared';

defineOptions({ name: 'PackageEditor' });

const props = defineProps<{ packageData: CoursePackage | null }>();
const emit = defineEmits<{ close: []; saved: [id: number, next: PackageEditNext] }>();
const formRef = ref<FormInst | null>(null);
const saving = ref(false);
const saveError = ref('');
const request = new AbortController();
const savedCourses = shallowRef<Course[] | null>(null);
const availableCourses = shallowRef<Course[]>([]);
const selectedCourseIds = shallowRef<number[]>([]);
const loadingCourses = ref(false);
const coursesError = ref('');
const canEditCourses = computed(() => props.packageData !== null && canChangePackageCourses(props.packageData.status));
const courseOptions = computed(() =>
  availableCourses.value.map(course => ({ label: packageCourseLabel(course), value: course.id }))
);
// 表单使用独立数据，输入或取消编辑不会直接修改列表中的对象。
const form = reactive({
  packageName: props.packageData?.packageName ?? '',
  description: props.packageData?.description ?? '',
  price: props.packageData ? props.packageData.price.toFixed(2) : ''
});
const rules: FormRules = {
  packageName: [
    { required: true, whitespace: true, message: '请输入套餐名称', trigger: ['input', 'blur'] },
    { max: 100, message: '套餐名称不能超过 100 个字符', trigger: 'blur' }
  ],
  description: { max: 1000, message: '套餐简介不能超过 1000 个字符', trigger: 'blur' },
  price: {
    required: true,
    validator: (_rule, value: string) => {
      const error = getPackagePriceError(value);
      return error ? new Error(error) : true;
    },
    trigger: ['input', 'blur']
  }
};

function close() {
  if (!saving.value) emit('close');
}

function handleVisible(show: boolean) {
  if (!show) close();
}

async function loadCourses() {
  const id = props.packageData?.id;
  if (id === undefined || loadingCourses.value) return;
  coursesError.value = '';
  loadingCourses.value = true;
  try {
    const [linked, choices] = await Promise.all([
      fetchPackageCourses(id, request.signal),
      canEditCourses.value ? fetchCourseList(request.signal) : undefined
    ]);
    if (request.signal.aborted) return;
    if (linked.error !== null || (choices && choices.error !== null)) {
      coursesError.value = '课程清单加载失败，原有选课将保留。';
      return;
    }
    const options = new Map((choices?.data ?? []).map(course => [course.id, course]));
    // 已关联的课程保留在选择列表中，避免因为列表与详情加载时间不同而漏选。
    linked.data.forEach(course => {
      if (!options.has(course.id)) options.set(course.id, course);
    });
    availableCourses.value = Array.from(options.values());
    savedCourses.value = linked.data;
    selectedCourseIds.value = linked.data.map(course => course.id);
  } finally {
    loadingCourses.value = false;
  }
}

function courseChanges(): number[] | undefined {
  if (!canEditCourses.value || savedCourses.value === null) return undefined;
  // 后端把传入的清单视为整体替换，只有用户确实改了选择才传。
  const savedIds = savedCourses.value.map(course => course.id);
  return hasCourseSelectionChanged(savedIds, selectedCourseIds.value) ? selectedCourseIds.value : undefined;
}

async function save(next: 'list' | 'publish' = 'list') {
  if (saving.value || !formRef.value) return;
  saving.value = true;
  saveError.value = '';
  try {
    form.packageName = form.packageName.trim();
    form.price = form.price.trim();
    try {
      await formRef.value.validate();
    } catch {
      return;
    }
    // 先校验原始价格文本，再转换为数值；简介为空时仍提交空字符串。
    const data: PackageAddDTO = {
      packageName: form.packageName,
      description: form.description.trim(),
      price: Number(form.price)
    };
    if (props.packageData) {
      const { id } = props.packageData;
      const result = await fetchUpdatePackage({ ...data, id, courseIds: courseChanges() });
      if (result.error !== null) {
        saveError.value = result.error;
        return;
      }
      window.$message?.success('套餐修改成功');
      emit('saved', id, next);
      return;
    }
    const result = await fetchAddPackage(data);
    if (result.error !== null) {
      saveError.value = result.error;
      return;
    }
    window.$message?.success('已保存为草稿');
    emit('saved', result.data, 'courses');
  } finally {
    saving.value = false;
  }
}

onMounted(loadCourses);
onBeforeUnmount(() => request.abort());
</script>

<template>
  <NModal
    :show="true"
    preset="card"
    :title="packageData ? '编辑套餐' : '新增套餐'"
    class="w-620px max-w-95vw"
    content-style="max-height: 65vh; overflow-y: auto"
    :mask-closable="!saving"
    :close-on-esc="!saving"
    :closable="!saving"
    @update:show="handleVisible"
  >
    <p class="mb-20px text-14px" style="color: var(--eams-muted)">
      {{ packageData ? `当前状态：${packageStatusText(packageData.status)}` : '填写套餐资料，保存草稿后选课。' }}
    </p>
    <NAlert v-if="saveError" type="error" class="mb-20px" :show-icon="false">{{ saveError }}</NAlert>
    <NForm ref="formRef" :model="form" :rules="rules" :disabled="saving" label-placement="top">
      <NFormItem label="套餐名称" path="packageName">
        <NInput v-model:value="form.packageName" placeholder="请输入套餐名称" :maxlength="100" show-count />
      </NFormItem>
      <NFormItem label="套餐价格（元）" path="price">
        <div class="w-full">
          <NInput v-model:value="form.price" placeholder="请输入价格，例如 199.00" inputmode="decimal">
            <template #prefix>¥</template>
          </NInput>
          <p class="mt-8px text-12px" style="color: var(--eams-muted)">允许为 0，最多保留两位小数。</p>
        </div>
      </NFormItem>
      <NFormItem label="套餐简介" path="description">
        <NInput
          v-model:value="form.description"
          type="textarea"
          :placeholder="packageData ? '选填，留空将清空原有简介' : '介绍套餐内容（选填）'"
          :maxlength="1000"
          show-count
          :autosize="{ minRows: 4, maxRows: 8 }"
        />
      </NFormItem>
    </NForm>
    <section
      v-if="packageData"
      aria-labelledby="package-courses-title"
      class="mt-4 border-t border-solid pt-4"
      style="border-color: var(--eams-border)"
    >
      <h3 id="package-courses-title" class="mb-2 font-600">包含课程</h3>
      <p v-if="loadingCourses" role="status" class="text-14px">正在加载课程清单…</p>
      <NAlert v-else-if="coursesError" type="warning" :show-icon="false">
        {{ coursesError }}
        <NButton text type="primary" :disabled="saving" @click="loadCourses">重试</NButton>
      </NAlert>
      <template v-else-if="canEditCourses">
        <NSelect
          v-model:value="selectedCourseIds"
          :options="courseOptions"
          :disabled="saving || !courseOptions.length"
          multiple
          filterable
          clearable
          aria-label="套餐包含课程"
          placeholder="按名称搜索并选择课程"
        />
        <p class="mt-2 text-13px" style="color: var(--eams-muted)">
          {{
            courseOptions.length
              ? '可以先加入草稿课程；学员页仅展示已上架课程。'
              : '暂无可选课程，请先在课程管理中新增课程。'
          }}
        </p>
      </template>
      <template v-else>
        <ul v-if="savedCourses?.length" class="flex flex-wrap gap-2" aria-label="已包含的课程">
          <li v-for="course in savedCourses" :key="course.id" class="break-words">
            <NTag size="small">{{ course.courseName }}</NTag>
          </li>
        </ul>
        <p v-else class="text-14px">暂无关联课程。</p>
        <p class="mt-2 text-13px" style="color: var(--eams-muted)">先下架套餐才能调整课程。</p>
      </template>
    </section>
    <template #footer>
      <NSpace justify="end">
        <NButton :disabled="saving" @click="close">取消</NButton>
        <NButton :type="canEditCourses ? 'default' : 'primary'" :loading="saving" @click="save()">
          {{ packageData ? '保存修改' : '保存草稿，继续选课' }}
        </NButton>
        <NButton
          v-if="canEditCourses"
          type="primary"
          :loading="saving"
          :disabled="savedCourses === null"
          @click="save('publish')"
        >
          保存并检查发布
        </NButton>
      </NSpace>
    </template>
  </NModal>
</template>
