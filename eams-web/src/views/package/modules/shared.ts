import type { Course } from '@/service/api';

export type PackageEditNext = 'list' | 'courses' | 'publish';

export function canChangePackageCourses(status: number): boolean {
  return status === 0 || status === 2;
}

export function isPublishedCourse(course: Course): boolean {
  return course.status === 1 && course.moderationReason === null;
}

export function packageCourseLabel(course: Course): string {
  if (course.moderationReason !== null) return `${course.courseName} · 平台下架`;
  if (course.status === 1) return `${course.courseName} · 已上架`;
  if (course.status === 0) return `${course.courseName} · 草稿`;
  return `${course.courseName} · 未上架`;
}

export function hasCourseSelectionChanged(savedIds: readonly number[], selectedIds: readonly number[]): boolean {
  const previous = new Set(savedIds);
  return previous.size !== selectedIds.length || selectedIds.some(id => !previous.has(id));
}
