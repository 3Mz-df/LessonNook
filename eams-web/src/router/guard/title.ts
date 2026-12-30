import type { RouteLocationNormalized, Router } from 'vue-router';
import { useTitle } from '@vueuse/core';
import { $t } from '@/locales';

export function updateDocumentTitle(route: RouteLocationNormalized): void {
  const { i18nKey, title } = route.meta;
  const pageTitle = i18nKey ? $t(i18nKey) : title;
  const appTitle = $t('system.title');

  useTitle(pageTitle ? `${pageTitle} | ${appTitle}` : appTitle);
}

export function createDocumentTitleGuard(router: Router): void {
  router.afterEach(updateDocumentTitle);
}
