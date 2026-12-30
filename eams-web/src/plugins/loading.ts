// @unocss-include
import { DARK_CLASS } from '@/constants/app';
import { toggleHtmlClass } from '@/utils/common';
import { localStg } from '@/utils/storage';
import { $t } from '@/locales';
import { themeSettings } from '@/theme/settings';

export function setupLoading(): void {
  const defaultDarkMode = themeSettings.themeScheme === 'dark';
  // 与主题初始化保持一致：开发环境用默认值，正式环境优先使用个人选择。
  const darkMode = import.meta.env.PROD ? (localStg.get('darkMode') ?? defaultDarkMode) : defaultDarkMode;
  if (darkMode) {
    toggleHtmlClass(DARK_CLASS).add();
  }

  const app = document.getElementById('app');
  if (!app) return;

  const title = document.createElement('div');
  title.className =
    'fixed inset-0 grid place-items-center bg-[var(--eams-chrome)] p-4 text-center text-18px font-medium';
  title.setAttribute('role', 'status');
  title.textContent = $t('system.title');
  app.replaceChildren(title);
}
