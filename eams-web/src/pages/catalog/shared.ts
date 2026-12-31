export function parseCatalogPage(value: unknown): number {
  const page = typeof value === 'string' && /^[1-9]\d*$/.test(value) ? Number(value) : 1;
  return Number.isInteger(page) && page <= 2_147_483_647 ? page : 1;
}

export function isCatalogId(value: string): boolean {
  return /^[1-9]\d{0,18}$/.test(value);
}
