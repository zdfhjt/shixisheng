<template>
  <div class="data-manage">
    <el-row :gutter="20">
      <el-col :span="8">
        <el-card class="action-card">
          <template #header>
            <div class="card-header">
              <span>数据爬取</span>
            </div>
          </template>
          <div class="action-content">
            <p>从实习僧网站爬取最新的实习职位数据</p>
            <el-button
              type="primary"
              size="large"
              :loading="crawling"
              @click="startCrawling"
              style="width: 100%; margin-top: 16px;"
            >
              <el-icon><Refresh /></el-icon>
              {{ crawling ? '爬取中...' : '开始爬取' }}
            </el-button>
          </div>
        </el-card>
      </el-col>
      
      <el-col :span="8">
        <el-card class="action-card">
          <template #header>
            <div class="card-header">
              <span>数据统计</span>
            </div>
          </template>
          <div class="stats-content">
            <div class="stat-row">
              <span class="stat-label">职位总数</span>
              <span class="stat-value">{{ stats.totalJobs }}</span>
            </div>
            <div class="stat-row">
              <span class="stat-label">公司总数</span>
              <span class="stat-value">{{ stats.totalCompanies }}</span>
            </div>
            <div class="stat-row">
              <span class="stat-label">覆盖城市</span>
              <span class="stat-value">{{ stats.totalCities }}</span>
            </div>
            <div class="stat-row">
              <span class="stat-label">最后更新</span>
              <span class="stat-value">{{ stats.lastUpdate }}</span>
            </div>
          </div>
        </el-card>
      </el-col>
      
      <el-col :span="8">
        <el-card class="action-card">
          <template #header>
            <div class="card-header">
              <span>数据修复</span>
            </div>
          </template>
          <div class="action-content">
            <p>修复缺失的薪资、公司、标签等字段</p>
            <el-button
              type="warning"
              size="large"
              :loading="fixing"
              @click="fixData"
              style="width: 100%; margin-top: 16px;"
            >
              <el-icon><Tools /></el-icon>
              {{ fixing ? '修复中...' : '修复数据' }}
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="data-table-card">
      <template #header>
        <div class="card-header">
          <span>职位数据管理</span>
          <el-button type="danger" size="small" @click="handleBatchDelete">
            批量删除
          </el-button>
        </div>
      </template>
      
      <el-table
        :data="jobList"
        v-loading="loading"
        stripe
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" />
        <el-table-column prop="title" label="职位名称" min-width="180" />
        <el-table-column prop="companyName" label="公司" min-width="150" />
        <el-table-column prop="city" label="城市" width="100" />
        <el-table-column prop="salary" label="薪资" width="120" />
        <el-table-column prop="crawlTime" label="爬取时间" width="180">
          <template #default="{ row }">
            {{ formatDate(row.crawlTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="viewDetail(row)">
              查看
            </el-button>
            <el-button type="danger" size="small" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="职位详情" width="600px">
      <el-descriptions :column="2" border v-if="currentJob">
        <el-descriptions-item label="职位ID">{{ currentJob.jobId }}</el-descriptions-item>
        <el-descriptions-item label="职位名称">{{ currentJob.title }}</el-descriptions-item>
        <el-descriptions-item label="公司名称">{{ currentJob.companyName }}</el-descriptions-item>
        <el-descriptions-item label="城市">{{ currentJob.city }}</el-descriptions-item>
        <el-descriptions-item label="薪资">{{ currentJob.salary }}</el-descriptions-item>
        <el-descriptions-item label="工作天数">{{ currentJob.workDaysPerWeek }}天/周</el-descriptions-item>
        <el-descriptions-item label="实习时长">{{ currentJob.internshipMonths }}个月</el-descriptions-item>
        <el-descriptions-item label="学历要求">{{ currentJob.degreeRequired }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ currentJob.status }}</el-descriptions-item>
        <el-descriptions-item label="分类">{{ currentJob.category }}</el-descriptions-item>
        <el-descriptions-item label="标签" :span="2">
          <el-tag v-for="tag in currentJob.tags" :key="tag" class="tag">
            {{ tag }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="爬取时间">{{ formatDate(currentJob.crawlTime) }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ formatDate(currentJob.updateTime) }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { spiderApi, jobApi, analysisApi } from '../api'
import axios from 'axios'

const crawling = ref(false)
const fixing = ref(false)
const loading = ref(false)
const jobList = ref([])
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)
const selectedRows = ref([])
const detailVisible = ref(false)
const currentJob = ref(null)

const stats = ref({
  totalJobs: 0,
  totalCompanies: 0,
  totalCities: 0,
  lastUpdate: '-'
})

const startCrawling = async () => {
  crawling.value = true
  try {
    await spiderApi.startCrawling()
    ElMessage.success('爬虫任务已启动')
    setTimeout(() => {
      loadData()
    }, 5000)
  } catch (error) {
    ElMessage.error('启动爬虫失败: ' + error.message)
  } finally {
    crawling.value = false
  }
}

const fixData = async () => {
  fixing.value = true
  try {
    await axios.post('/api/fix/all')
    ElMessage.success('数据修复完成')
    setTimeout(() => {
      loadData()
    }, 1000)
  } catch (error) {
    ElMessage.error('数据修复失败: ' + error.message)
  } finally {
    fixing.value = false
  }
}

const loadData = async () => {
  loading.value = true
  try {
    const [jobsRes, overviewRes] = await Promise.all([
      jobApi.getAllJobs({ page: currentPage.value - 1, size: pageSize.value }),
      analysisApi.getOverview()
    ])
    jobList.value = jobsRes.data.content || []
    total.value = jobsRes.data.totalElements || 0
    
    stats.value.totalJobs = overviewRes.data.totalJobs || 0
    stats.value.totalCompanies = overviewRes.data.totalCompanies || 0
  } catch (error) {
    console.error('加载数据失败:', error)
  } finally {
    loading.value = false
  }
}

const handleSelectionChange = (selection) => {
  selectedRows.value = selection
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除这个职位吗？', '提示', {
      type: 'warning'
    })
    await jobApi.deleteJob(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败: ' + error.message)
    }
  }
}

const handleBatchDelete = async () => {
  if (selectedRows.value.length === 0) {
    ElMessage.warning('请选择要删除的数据')
    return
  }
  try {
    await ElMessageBox.confirm(`确定要删除选中的 ${selectedRows.value.length} 条数据吗？`, '提示', {
      type: 'warning'
    })
    await Promise.all(selectedRows.value.map(row => jobApi.deleteJob(row.id)))
    ElMessage.success('批量删除成功')
    loadData()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败: ' + error.message)
    }
  }
}

const viewDetail = (row) => {
  currentJob.value = row
  detailVisible.value = true
}

const handleSizeChange = (val) => {
  pageSize.value = val
  loadData()
}

const handleCurrentChange = (val) => {
  currentPage.value = val
  loadData()
}

const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  const date = new Date(dateStr)
  return date.toLocaleString('zh-CN')
}

onMounted(loadData)
</script>

<style scoped>
.data-manage {
  padding-bottom: 20px;
}

.action-card {
  height: 200px;
}

.card-header {
  font-size: 16px;
  font-weight: bold;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.action-content p {
  color: #666;
  margin: 0;
}

.stats-content {
  padding: 8px 0;
}

.stat-row {
  display: flex;
  justify-content: space-between;
  padding: 12px 0;
  border-bottom: 1px solid #eee;
}

.stat-row:last-child {
  border-bottom: none;
}

.stat-label {
  color: #666;
}

.stat-value {
  font-weight: bold;
  color: #333;
}

.status-content {
  padding: 8px 0;
}

.status-item {
  display: flex;
  align-items: center;
  padding: 12px 0;
  gap: 12px;
}

.data-table-card {
  margin-top: 20px;
}

.pagination {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}

.tag {
  margin-right: 8px;
  margin-bottom: 4px;
}
</style>
