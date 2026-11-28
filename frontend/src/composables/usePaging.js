import { reactive, ref } from 'vue'

/**
 * 分页列表通用逻辑
 * @param fetcher (query) => Promise<{ list, total }>
 */
export function usePaging(fetcher, defaults = {}) {
  const list = ref([])
  const total = ref(0)
  const loading = ref(false)
  const query = reactive({ page: 1, size: 10, ...defaults })

  async function load() {
    loading.value = true
    try {
      const res = await fetcher(query)
      list.value = res.list || []
      total.value = Number(res.total || 0)
    } catch (e) {
      list.value = []
    } finally {
      loading.value = false
    }
  }

  /** 条件变化后回到第一页重新查询 */
  function search() {
    query.page = 1
    load()
  }

  return { list, total, loading, query, load, search }
}
