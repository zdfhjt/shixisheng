<template>
  <div class="job-search">
    <el-card class="search-card">
      <el-form :model="searchForm" inline>
        <el-form-item label="关键词">
          <el-input
            v-model="searchForm.keyword"
            placeholder="职位名称或公司"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="城市">
          <el-select
            v-model="searchForm.city"
            placeholder="选择城市"
            clearable
            style="width: 150px"
          >
            <el-option
              v-for="city in cities"
              :key="city"
              :label="city"
              :value="city"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="分类">
          <el-select
            v-model="searchForm.category"
            placeholder="选择分类"
            clearable
            style="width: 150px"
          >
            <el-option
              v-for="cat in categories"
              :key="cat"
              :label="cat"
              :value="cat"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="result-card">
      <template #header>
        <div class="card-header">
          <span>搜索结果 (共 {{ total }} 条)</span>
        </div>
      </template>
      
      <el-table :data="jobList" v-loading="loading" stripe>
        <el-table-column prop="title" label="职位名称" min-width="180">
          <template #default="{ row }">
            <div class="job-title">{{ row.title }}</div>
            <div class="job-tags">
              <el-tag
                v-for="tag in row.tags?.slice(0, 3)"
                :key="tag"
                size="small"
                class="tag"
              >
                {{ tag }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="companyName" label="公司" min-width="150" />
        <el-table-column prop="city" label="城市" width="100" />
        <el-table-column prop="salary" label="薪资" width="120">
          <template #default="{ row }">
            <span class="salary">{{ row.salary || '面议' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="workDaysPerWeek" label="工作天数" width="100">
          <template #default="{ row }">
            {{ row.workDaysPerWeek ? row.workDaysPerWeek + '天/周' : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="internshipMonths" label="实习时长" width="100">
          <template #default="{ row }">
            {{ row.internshipMonths ? row.internshipMonths + '个月' : '-' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="viewDetail(row)">
              详情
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
    <el-dialog
      v-model="detailVisible"
      title="职位详情"
      width="600px"
    >
      <div v-if="currentJob" class="job-detail">
        <h3>{{ currentJob.title }}</h3>
        <p class="company">{{ currentJob.companyName }}</p>
        
        <el-divider />
        
        <div class="detail-item">
          <span class="label">工作地点：</span>
          <span>{{ currentJob.city }} {{ currentJob.district }}</span>
        </div>
        <div class="detail-item">
          <span class="label">薪资待遇：</span>
          <span class="salary-text">{{ currentJob.salary || '面议' }}</span>
        </div>
        <div class="detail-item">
          <span class="label">工作天数：</span>
          <span>{{ currentJob.workDaysPerWeek ? currentJob.workDaysPerWeek + '天/周' : '-' }}</span>
        </div>
        <div class="detail-item">
          <span class="label">实习时长：</span>
          <span>{{ currentJob.internshipMonths ? currentJob.internshipMonths + '个月' : '-' }}</span>
        </div>
        <div class="detail-item">
          <span class="label">学历要求：</span>
          <span>{{ currentJob.degreeRequired || '不限' }}</span>
        </div>
        
        <el-divider />
        
        <div class="detail-item">
          <span class="label">职位标签：</span>
          <div class="tags">
            <el-tag
              v-for="tag in currentJob.tags"
              :key="tag"
              class="detail-tag"
            >
              {{ tag }}
            </el-tag>
          </div>
        </div>
        
        <div class="detail-item" v-if="currentJob.description">
          <span class="label">职位描述：</span>
          <p class="description">{{ currentJob.description }}</p>
        </div>
        
        <div class="detail-item" v-if="currentJob.requirements?.length">
          <span class="label">任职要求：</span>
          <ul>
            <li v-for="(req, i) in currentJob.requirements" :key="i">{{ req }}</li>
          </ul>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { analysisApi } from '../api'

const searchForm = ref({
  keyword: '',
  city: '',
  category: ''
})

const cities = ref(['北京', '上海', '广州', '深圳', '杭州', '成都', '武汉', '南京', '西安'])
const categories = ref(['技术', '产品', '设计', '运营', '市场', '销售', '职能'])

const jobList = ref([])
const loading = ref(false)
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)

const detailVisible = ref(false)
const currentJob = ref(null)

const loadJobs = async () => {
  loading.value = true
  try {
    const res = await analysisApi.searchJobs({
      keyword: searchForm.value.keyword,
      city: searchForm.value.city,
      category: searchForm.value.category,
      page: currentPage.value - 1,
      size: pageSize.value
    })
    jobList.value = res.data.content || []
    total.value = res.data.totalElements || 0
  } catch (error) {
    console.error('搜索失败:', error)
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  currentPage.value = 1
  loadJobs()
}

const handleReset = () => {
  searchForm.value = { keyword: '', city: '', category: '' }
  handleSearch()
}

const handleSizeChange = (val) => {
  pageSize.value = val
  loadJobs()
}

const handleCurrentChange = (val) => {
  currentPage.value = val
  loadJobs()
}

const viewDetail = (job) => {
  currentJob.value = job
  detailVisible.value = true
}

onMounted(loadJobs)
</script>

<style scoped>
.job-search {
  padding-bottom: 20px;
}

.search-card {
  margin-bottom: 20px;
}

.card-header {
  font-size: 16px;
  font-weight: bold;
}

.job-title {
  font-weight: bold;
  color: #333;
  margin-bottom: 8px;
}

.job-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.tag {
  margin-right: 4px;
}

.salary {
  color: #f56c6c;
  font-weight: bold;
}

.pagination {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}

.job-detail h3 {
  margin: 0 0 8px 0;
  color: #333;
}

.job-detail .company {
  color: #666;
  margin-bottom: 16px;
}

.detail-item {
  margin-bottom: 12px;
  display: flex;
  align-items: flex-start;
}

.detail-item .label {
  color: #999;
  width: 80px;
  flex-shrink: 0;
}

.salary-text {
  color: #f56c6c;
  font-weight: bold;
  font-size: 16px;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.detail-tag {
  margin-right: 8px;
}

.description {
  color: #666;
  line-height: 1.6;
  margin: 0;
}
</style>
