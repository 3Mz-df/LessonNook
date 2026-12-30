<script setup lang="ts">
import { BRAND_NAME } from '@/constants/brand';
</script>

<template>
  <div class="app-logo" role="img" :aria-label="BRAND_NAME">
    <SvgIcon local-icon="logo" class="size-full" />
  </div>
</template>
