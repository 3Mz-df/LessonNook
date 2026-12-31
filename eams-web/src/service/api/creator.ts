import { courseRequest } from '../request';
import type { CreatorProfile } from './catalog';

export type CreatorProfileInput = Pick<CreatorProfile, 'displayName' | 'bio'>;

export interface CreatorCourseInsights {
  enrolledLearners: number;
  completedLearners: number;
  lessonCount: number;
}

export function fetchCreatorProfile(signal: AbortSignal) {
  return courseRequest<CreatorProfile>({ url: '/creator/profile', signal });
}

export function saveCreatorProfile(data: CreatorProfileInput) {
  return courseRequest<void>({ url: '/creator/profile', method: 'put', data });
}

function creatorCoursePath(courseId: number) {
  return `/creator/courses/${courseId}`;
}

export function fetchFreeCourseShare(courseId: number, signal: AbortSignal) {
  return courseRequest<number | null>({ url: `${creatorCoursePath(courseId)}/free-share`, signal });
}

export function publishFreeCourse(courseId: number) {
  return courseRequest<number>({ url: `${creatorCoursePath(courseId)}/free-share`, method: 'put' });
}

export function fetchCreatorCourseInsights(courseId: number, signal: AbortSignal) {
  return courseRequest<CreatorCourseInsights>({ url: `${creatorCoursePath(courseId)}/insights`, signal });
}
