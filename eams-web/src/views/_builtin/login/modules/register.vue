<script setup lang="ts">
import { reactive, ref } from 'vue';
import type { FormInst, FormRules } from 'naive-ui';
import { fetchRegister } from '@/service/api';
import { useRouterPush } from '@/hooks/common/router';

defineOptions({ name: 'Register' });

const { toggleLoginModule } = useRouterPush();
const formRef = ref<FormInst | null>(null);
const submitting = ref(false);
const model = reactive({ username: '', password: '', confirmPassword: '' });
const rules: FormRules = {
  username: {
    required: true,
    pattern: /^[A-Za-z0-9_]{2,20}$/,
    message: '请输入 2 到 20 位字母、数字或下划线'
  },
  password: {
    required: true,
    validator: (_rule, value: string) => {
      if (!value?.trim() || value.length < 8) return new Error('密码至少 8 个字符');
      if (new TextEncoder().encode(value).length > 72) return new Error('密码不能超过 72 字节');
      return true;
    }
  },
  confirmPassword: {
    required: true,
    validator: (_rule, value: string) => {
      if (!value) return new Error('请再输入一次密码');
      return value === model.password || new Error('两次输入的密码不一致');
    }
  }
};

async function submit() {
  if (submitting.value || !formRef.value) return;
  submitting.value = true;
  try {
    model.username = model.username.trim();
    await formRef.value.validate();
    const result = await fetchRegister(model.username, model.password);
    if (result.error !== null) return;
    window.$message?.success('注册成功，请登录');
    await toggleLoginModule('pwd-login');
  } catch {
    // 表单组件在对应字段下显示校验提示。
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <NForm ref="formRef" :model="model" :rules="rules" size="large" label-placement="top" @submit.prevent="submit">
    <NFormItem label="用户名" path="username" :label-props="{ for: 'register-username' }">
      <NInput
        v-model:value="model.username"
        :maxlength="20"
        :input-props="{ id: 'register-username', autocomplete: 'username' }"
        placeholder="字母、数字或下划线"
      />
    </NFormItem>
    <NFormItem label="密码" path="password" :label-props="{ for: 'register-password' }">
      <NInput
        v-model:value="model.password"
        type="password"
        show-password-on="click"
        :input-props="{ id: 'register-password', autocomplete: 'new-password' }"
        placeholder="至少 8 个字符"
      />
    </NFormItem>
    <NFormItem label="确认密码" path="confirmPassword" :label-props="{ for: 'register-confirm-password' }">
      <NInput
        v-model:value="model.confirmPassword"
        type="password"
        show-password-on="click"
        :input-props="{ id: 'register-confirm-password', autocomplete: 'new-password' }"
        placeholder="再输入一次密码"
      />
    </NFormItem>
    <NButton type="primary" attr-type="submit" size="large" block :loading="submitting">注册</NButton>
  </NForm>
</template>
