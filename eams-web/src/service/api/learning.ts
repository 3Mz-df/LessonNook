import { localStg } from '@/utils/storage';
import { catalogRequest, courseRequest, courseServiceBaseURL } from '../request';
import type { RequestResult } from '../request/eams';
import type { PageResult } from './types';

export interface LearningCourse {
  id: number;
  courseName: string;
  description: string | null;
  available: boolean;
  lastLessonTitle: string | null;
  positionSeconds: number;
  lessonCount: number;
  completedLessons: number;
}

export interface LessonProgress {
  positionSeconds: number;
  completed: boolean;
}

export interface LearningLesson extends LessonProgress {
  id: number;
  title: string;
  sortOrder: number;
  videoAvailable: boolean;
}

export interface LearningCourseDetail {
  id: number;
  courseName: string;
  description: string | null;
  lastLessonId: number | null;
  lessons: LearningLesson[];
}

const learningURL = '/learning';
let sessionQueue = Promise.resolve();

export function fetchEnrolledCourseIds(packageId: string, signal: AbortSignal) {
  return courseRequest<number[]>({ url: `${learningURL}/packages/${packageId}/enrollments`, signal });
}

export function fetchCourseEnrollment(courseId: number, signal: AbortSignal) {
  return courseRequest<boolean>({ url: `${learningURL}/courses/${courseId}/enrollment`, signal });
}

export function enrollCourse(packageId: string, courseId: number) {
  return courseRequest<void>({
    url: `${learningURL}/packages/${packageId}/courses/${courseId}/enrollment`,
    method: 'put'
  });
}

export function fetchLearningCourses(pageNum: number, signal: AbortSignal) {
  return courseRequest<PageResult<LearningCourse>>({ url: `${learningURL}/courses`, params: { pageNum }, signal });
}

export function fetchLearningCourse(courseId: string, signal: AbortSignal) {
  return courseRequest<LearningCourseDetail>({ url: `${learningURL}/courses/${courseId}`, signal });
}

function lessonURL(courseId: number, lessonId: number) {
  return `${learningURL}/courses/${courseId}/lessons/${lessonId}`;
}

export function learningVideoURL(courseId: number, lessonId: number) {
  return `${courseServiceBaseURL.replace(/\/$/, '')}${lessonURL(courseId, lessonId)}/video`;
}

export function creatorPreviewVideoURL(courseId: number, lessonId: number) {
  return `${courseServiceBaseURL.replace(/\/$/, '')}${learningURL}/preview/courses/${courseId}/lessons/${lessonId}/video`;
}

export function saveLessonProgress(courseId: number, lessonId: number, progress: LessonProgress) {
  return courseRequest<void>({
    url: `${lessonURL(courseId, lessonId)}/progress`,
    method: 'put',
    data: progress,
    adapter: 'fetch',
    fetchOptions: { keepalive: true }
  });
}

function scheduleSession(operation: () => Promise<RequestResult<void>>) {
  // 顺序执行写 Cookie 和清 Cookie，避免退出时较慢的播放请求把 Cookie 重新写回来。
  const next = sessionQueue.then(operation);
  sessionQueue = next.then(
    () => undefined,
    () => undefined
  );
  return next;
}

export function openPlaybackSession() {
  const token = localStg.get('token');
  return scheduleSession(() => {
    if (!token || localStg.get('token') !== token) {
      return Promise.resolve({ data: null, error: '请重新登录后播放' });
    }
    return courseRequest<void>({ url: `${learningURL}/session`, method: 'post' });
  });
}

export function closePlaybackSession() {
  return scheduleSession(() =>
    catalogRequest<void>({ url: `${learningURL}/session`, method: 'delete', timeout: 3000 })
  );
}
