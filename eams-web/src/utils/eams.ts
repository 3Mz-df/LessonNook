/** 后端返回的 LocalDateTime 只调整显示，不擅自转换时区。 */
export function formatDateTime(value: string | null | undefined) {
  return value ? value.replace('T', ' ').slice(0, 19) : '—';
}

export function displayText(value: string | number | null | undefined) {
  return value === null || value === undefined || value === '' ? '—' : String(value);
}

export function userStatusText(status: number | null) {
  if (status === 1) return '启用';
  if (status === 0) return '禁用';
  return displayText(status);
}

export function packageStatusText(status: number | null) {
  if (status === 0) return '草稿';
  if (status === 1) return '上架';
  if (status === 2) return '下架';
  return displayText(status);
}

/** 保留原始输入进行校验，避免空字符串变成0或多余小数被自动舍入。 */
export function getPackagePriceError(value: string) {
  const price = value.trim();
  if (!price) return '请输入套餐价格';
  if (!/^\d+(?:\.\d{1,2})?$/.test(price)) return '请输入非负金额，小数部分最多两位';
  if (Number(price) > 99999999.99) return '套餐价格不能超过 99999999.99 元';
  return null;
}

/** 将后端保存的秒数显示为播放器时间。 */
export function formatPlaybackTime(seconds: number) {
  const total = Math.max(0, Math.floor(seconds));
  const parts = [Math.floor(total / 3600), Math.floor(total / 60) % 60, total % 60];
  return parts
    .slice(parts[0] ? 0 : 1)
    .map(part => String(part).padStart(2, '0'))
    .join(':');
}
