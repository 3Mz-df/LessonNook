import { catalogRequest, courseServiceBaseURL } from '../request';
import type { RequestResult } from '../request/eams';
import type { Course, CoursePackage, PageResult } from './types';

export type CatalogPackage = Pick<CoursePackage, 'id' | 'packageName' | 'description' | 'price'>;

export interface CatalogLesson {
  id: number;
  title: string;
  sortOrder: number;
  previewAvailable: boolean;
}

export interface CatalogPackageDetail {
  packageInfo: CatalogPackage;
  courses: Pick<Course, 'id' | 'courseName' | 'description'>[];
}

export interface CatalogCourse {
  id: number;
  courseName: string;
  description: string | null;
  audience: string | null;
  learningObjectives: string | null;
  creatorId: number | null;
  freePackageId: number | null;
}

export interface CreatorProfile {
  id: number;
  displayName: string;
  bio: string;
}

export interface CatalogCourseDetail {
  course: CatalogCourse;
  creator: CreatorProfile | null;
  lessons: CatalogLesson[];
}

export interface CatalogCreatorPage {
  creator: CreatorProfile;
  courses: PageResult<CatalogCourse>;
}

export function fetchCatalogCourses(pageNum: number, signal: AbortSignal) {
  return catalogRequest<PageResult<CatalogCourse>>({ url: '/catalog/courses', params: { pageNum }, signal });
}

export function fetchCatalogCourse(id: string, signal: AbortSignal) {
  return catalogRequest<CatalogCourseDetail>({ url: `/catalog/courses/${id}`, signal });
}

export function fetchCatalogCreator(id: string, pageNum: number, signal: AbortSignal) {
  return catalogRequest<CatalogCreatorPage>({ url: `/catalog/creators/${id}`, params: { pageNum }, signal });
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

function publicLessonsPath(courseId: number) {
  return `/catalog/courses/${courseId}/lessons`;
}

export function fetchCatalogLessons(courseId: number, signal: AbortSignal) {
  return catalogRequest<CatalogLesson[]>({ url: publicLessonsPath(courseId), signal });
}

export function catalogPreviewURL(courseId: number, lessonId: number) {
  return `${courseServiceBaseURL.replace(/\/$/, '')}${publicLessonsPath(courseId)}/${lessonId}/preview`;
}
