import { catalogRequest } from '../request';
import type { RequestResult } from '../request/eams';
import type { Course, CoursePackage, PageResult } from './types';

export type CatalogPackage = Pick<CoursePackage, 'id' | 'packageName' | 'description' | 'price'>;

export interface CatalogPackageDetail {
  packageInfo: CatalogPackage;
  courses: Pick<Course, 'id' | 'courseName' | 'description'>[];
}

export function fetchCatalogPackages(
  pageNum: number,
  signal: AbortSignal
): Promise<RequestResult<PageResult<CatalogPackage>>> {
  return catalogRequest({ url: '/catalog/packages', method: 'get', params: { pageNum }, signal });
}

export function fetchCatalogPackage(id: string, signal: AbortSignal): Promise<RequestResult<CatalogPackageDetail>> {
  return catalogRequest({ url: `/catalog/packages/${id}`, method: 'get', signal });
}
