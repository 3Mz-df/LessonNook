import { ref, shallowRef, watch } from 'vue';
import type { WatchSource } from 'vue';
import type { RequestResult } from '@/service/request/eams';

/** 输入变化时取消旧请求，只应用最新结果。 */
export function useRequestResource<Key, Data>(
  source: WatchSource<Key>,
  load: (key: Key, signal: AbortSignal) => Promise<RequestResult<Data>>
) {
  const data = shallowRef<Data | null>(null);
  const loading = ref(true);
  const loadError = ref('');
  const revision = ref(0);

  function reload() {
    revision.value += 1;
  }

  watch(
    [source, revision],
    async ([key], _previous, onCleanup) => {
      const request = new AbortController();
      onCleanup(() => request.abort());
      data.value = null;
      loadError.value = '';
      loading.value = true;
      const result = await load(key, request.signal);
      if (request.signal.aborted) return;
      data.value = result.data;
      loadError.value = result.error ?? '';
      loading.value = false;
    },
    { immediate: true }
  );

  return { data, loading, loadError, reload };
}
