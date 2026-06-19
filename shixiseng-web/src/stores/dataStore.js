import { defineStore } from 'pinia'
import { ref } from 'vue'
import { analysisApi } from '../api'

export const useDataStore = defineStore('data', () => {
  const overview = ref({})
  const cityData = ref({ cities: [], counts: [] })
  const categoryData = ref({ categories: [], counts: [] })
  const salaryData = ref({})
  const tagsData = ref({ tags: [], counts: [] })
  const loading = ref(false)

  const fetchOverview = async () => {
    const res = await analysisApi.getOverview()
    overview.value = res.data
  }

  const fetchCityData = async () => {
    const res = await analysisApi.getCityDistribution()
    cityData.value = res.data
  }

  const fetchAllData = async () => {
    loading.value = true
    try {
      await Promise.all([
        fetchOverview(),
        fetchCityData(),
        analysisApi.getCategoryDistribution().then(r => categoryData.value = r.data),
        analysisApi.getSalaryAnalysis().then(r => salaryData.value = r.data),
        analysisApi.getHotTags().then(r => tagsData.value = r.data)
      ])
    } finally {
      loading.value = false
    }
  }

  return {
    overview,
    cityData,
    categoryData,
    salaryData,
    tagsData,
    loading,
    fetchOverview,
    fetchCityData,
    fetchAllData
  }
})
