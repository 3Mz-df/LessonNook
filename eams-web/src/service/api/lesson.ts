import { courseRequest } from '../request';

export interface CourseLessonInput {
  title: string;
  sortOrder: number;
  previewEnabled: boolean;
}

export interface CourseLesson extends CourseLessonInput {
  id: number;
  videoUploaded: boolean;
}

function lessonsPath(courseId: number) {
  return `/course/${courseId}/lessons`;
}

export function fetchCourseLessons(courseId: number, signal: AbortSignal) {
  return courseRequest<CourseLesson[]>({ url: lessonsPath(courseId), signal });
}

export function addCourseLesson(courseId: number, data: CourseLessonInput, signal: AbortSignal) {
  return courseRequest<number>({ url: lessonsPath(courseId), method: 'post', data, signal });
}

export function updateCourseLesson(courseId: number, lessonId: number, data: CourseLessonInput, signal: AbortSignal) {
  return courseRequest<void>({ url: `${lessonsPath(courseId)}/${lessonId}`, method: 'put', data, signal });
}

export function deleteCourseLesson(courseId: number, lessonId: number, signal: AbortSignal) {
  return courseRequest<void>({ url: `${lessonsPath(courseId)}/${lessonId}`, method: 'delete', signal });
}

export function uploadCourseLessonVideo(
  courseId: number,
  lessonId: number,
  file: File,
  signal: AbortSignal,
  onProgress: (percent: number) => void
) {
  const data = new FormData();
  data.append('file', file);
  return courseRequest<void>({
    url: `${lessonsPath(courseId)}/${lessonId}/video`,
    method: 'put',
    data,
    signal,
    // 视频传输使用独立超时，其他 JSON 请求沿用原来的设置。
    timeout: 15 * 60_000,
    onUploadProgress: ({ loaded, total }) => {
      if (total && total > 0) onProgress(Math.min(100, Math.floor((loaded / total) * 100)));
    }
  });
}
