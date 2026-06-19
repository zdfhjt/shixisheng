import { createRouter, createWebHistory } from 'vue-router'
import Layout from '../views/Layout.vue'
import Dashboard from '../views/Dashboard.vue'
import CityAnalysis from '../views/CityAnalysis.vue'
import SalaryAnalysis from '../views/SalaryAnalysis.vue'
import CompanyAnalysis from '../views/CompanyAnalysis.vue'
import JobSearch from '../views/JobSearch.vue'
import DataManage from '../views/DataManage.vue'

const routes = [
  {
    path: '/',
    component: Layout,
    children: [
      { path: '', name: 'Dashboard', component: Dashboard },
      { path: 'city', name: 'CityAnalysis', component: CityAnalysis },
      { path: 'salary', name: 'SalaryAnalysis', component: SalaryAnalysis },
      { path: 'company', name: 'CompanyAnalysis', component: CompanyAnalysis },
      { path: 'jobs', name: 'JobSearch', component: JobSearch },
      { path: 'manage', name: 'DataManage', component: DataManage }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
