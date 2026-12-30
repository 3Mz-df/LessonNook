import { request } from '../request';
import type { PageResult } from './types';

export type CreatorApplicationStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface CreatorApplication {
  id: number;
  userId: number;
  username: string | null;
  reason: string;
  status: CreatorApplicationStatus;
  reviewNote: string | null;
  submittedAt: string;
  reviewedAt: string | null;
}

export const creatorApplicationStatusLabels: Record<CreatorApplicationStatus, string> = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回'
};

const url = '/system/creator-applications';

export function fetchMyCreatorApplication() {
  return request<CreatorApplication | null>({ url: `${url}/me` });
}

export function submitCreatorApplication(reason: string) {
  return request<number>({ url, method: 'post', data: { reason } });
}

export function fetchCreatorApplicationPage(
  pageNum: number,
  pageSize: number,
  status: CreatorApplicationStatus | null
) {
  return request<PageResult<CreatorApplication>>({ url, params: { pageNum, pageSize, status } });
}

export function reviewCreatorApplication(id: number, approved: boolean, note: string) {
  return request<void>({ url: `${url}/${id}/review`, method: 'put', data: { approved, note } });
}
