import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000
})

// 数据分析API
export const analysisApi = {
  getOverview: () => api.get('/analysis/overview'),
  getCityDistribution: () => api.get('/analysis/city-distribution'),
  getCategoryDistribution: () => api.get('/analysis/category-distribution'),
  getSalaryAnalysis: () => api.get('/analysis/salary'),
  getCompanyScaleAnalysis: () => api.get('/analysis/company-scale'),
  getIndustryAnalysis: () => api.get('/analysis/industry'),
  getHotTags: () => api.get('/analysis/hot-tags'),
  getWorkDaysAnalysis: () => api.get('/analysis/work-days'),
  getInternshipMonthsAnalysis: () => api.get('/analysis/internship-months'),
  searchJobs: (params) => api.get('/analysis/search', { params })
}

// 爬虫API
export const spiderApi = {
  startCrawling: () => api.post('/spider/start'),
  crawlCompany: (companyId) => api.post(`/spider/company/${companyId}`)
}

// 数据修复API
export const fixApi = {
  fixAll: () => api.post('/fix/all'),
  fixInternships: () => api.post('/fix/internships'),
  generateCompanies: () => api.post('/fix/companies')
}

// 职位API
export const jobApi = {
  getAllJobs: (params) => api.get('/internships', { params }),
  getJobById: (id) => api.get(`/internships/${id}`),
  getJobsByCity: (city, params) => api.get(`/internships/city/${city}`, { params }),
  getJobsByCompany: (company) => api.get(`/internships/company/${company}`),
  getJobsByCategory: (category, params) => api.get(`/internships/category/${category}`, { params }),
  createJob: (data) => api.post('/internships', data),
  deleteJob: (id) => api.delete(`/internships/${id}`)
}

export default api
