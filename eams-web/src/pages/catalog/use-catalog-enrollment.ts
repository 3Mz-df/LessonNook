import { ref, shallowRef, watch } from 'vue';
import type { WatchSource } from 'vue';
import { enrollCourse, fetchCourseEnrollment, fetchEnrolledCourseIds } from '@/service/api/learning';
import type { RequestResult } from '@/service/request/eams';
import { useAuthStore } from '@/store/modules/auth';

export type EnrollmentSource =
  | { kind: 'package'; packageId: number; free: boolean }
  | { kind: 'course'; courseId: number; packageId: number | null };

function claimPackage(source: EnrollmentSource): number | null {
  return source.kind === 'package' && !source.free ? null : source.packageId;
}

async function loadEnrolled(source: EnrollmentSource, signal: AbortSignal): Promise<RequestResult<number[]>> {
  if (source.kind === 'package') return fetchEnrolledCourseIds(String(source.packageId), signal);
  const result = await fetchCourseEnrollment(source.courseId, signal);
  if (result.error !== null) return result;
  return { data: result.data ? [source.courseId] : [], error: null };
}

export function useCatalogEnrollment(source: WatchSource<EnrollmentSource | null>) {
  const auth = useAuthStore();
  const enrolledIds = shallowRef<ReadonlySet<number>>(new Set());
  const enrollmentLoading = ref(false);
  const enrollmentError = ref('');
  const enrollingId = ref<number | null>(null);
  const version = ref(0);
  let target: EnrollmentSource | null = null;

  function retryEnrollment() {
    version.value += 1;
  }

  async function claim(courseId: number) {
    const current = target;
    const packageId = current && claimPackage(current);
    if (!packageId || !auth.canLearn || enrollingId.value !== null || enrollmentLoading.value || enrollmentError.value)
      return;
    const token = auth.token;
    enrollingId.value = courseId;
    try {
      const result = await enrollCourse(String(packageId), courseId);
      if (result.error !== null || target !== current || auth.token !== token) return;
      enrolledIds.value = new Set([...enrolledIds.value, courseId]);
      window.$message?.success('领取成功，已加入我的课程');
    } finally {
      enrollingId.value = null;
    }
  }

  watch(
    [source, () => auth.canLearn, () => auth.token, version],
    async ([current, canLearn], _previous, onCleanup) => {
      const request = new AbortController();
      onCleanup(() => request.abort());
      target = current;
      enrolledIds.value = new Set();
      enrollmentError.value = '';
      enrollmentLoading.value = Boolean(current && canLearn);
      if (!current || !canLearn) return;
      const result = await loadEnrolled(current, request.signal);
      if (request.signal.aborted) return;
      if (result.error === null) enrolledIds.value = new Set(result.data);
      else enrollmentError.value = result.error;
      enrollmentLoading.value = false;
    },
    { immediate: true }
  );

  return { enrolledIds, enrollmentLoading, enrollmentError, enrollingId, retryEnrollment, claim };
}
