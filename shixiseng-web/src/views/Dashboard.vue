<template>
  <div class="dashboard">
    <!-- 统计卡片 -->
    <el-row :gutter="20" class="stats-row">
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-icon" style="background: #409EFF;">
            <el-icon size="40" color="#fff"><Document /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ overview.totalJobs || 0 }}</div>
            <div class="stat-label">职位总数</div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-icon" style="background: #67C23A;">
            <el-icon size="40" color="#fff"><OfficeBuilding /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ overview.totalCompanies || 0 }}</div>
            <div class="stat-label">公司总数</div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-icon" style="background: #E6A23C;">
            <el-icon size="40" color="#fff"><Money /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ overview.avgSalary || 0 }}</div>
            <div class="stat-label">平均日薪(元)</div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-icon" style="background: #F56C6C;">
            <el-icon size="40" color="#fff"><MapLocation /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ hotCities.length }}</div>
            <div class="stat-label">热门城市</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 图表区域 -->
    <el-row :gutter="20" class="charts-row">
      <el-col :span="12">
        <el-card class="chart-card">
          <template #header>
            <div class="card-header">
              <span>城市分布TOP10</span>
            </div>
          </template>
          <v-chart class="chart" :option="cityChartOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="chart-card">
          <template #header>
            <div class="card-header">
              <span>热门标签</span>
            </div>
          </template>
          <v-chart class="chart" :option="tagsChartOption" autoresize />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="charts-row">
      <el-col :span="12">
        <el-card class="chart-card">
          <template #header>
            <div class="card-header">
              <span>职位分类分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="categoryChartOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="chart-card">
          <template #header>
            <div class="card-header">
              <span>薪资区间分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="salaryChartOption" autoresize />
        </el-card>
      </el-col>
    </el-row>

    <!-- 热门城市标签 -->
    <el-card class="city-tags-card">
      <template #header>
        <div class="card-header">
          <span>热门城市</span>
        </div>
      </template>
      <div class="city-tags">
        <el-tag
          v-for="city in hotCities"
          :key="city"
          type="primary"
          effect="dark"
          class="city-tag"
        >
          {{ city }}
        </el-tag>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import * as echarts from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, PieChart } from 'echarts/charts'
import {
  GridComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent
} from 'echarts/components'
import VChart from 'vue-echarts'
import { analysisApi } from '../api'

const { use } = echarts

use([
  CanvasRenderer,
  BarChart,
  PieChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent
])

const overview = ref({})
const hotCities = ref([])
const cityData = ref({ cities: [], counts: [] })
const tagsData = ref({ tags: [], counts: [] })
const categoryData = ref({ categories: [], counts: [] })
const salaryData = ref({ salaryRanges: {} })

const cityChartOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
  xAxis: {
    type: 'category',
    data: cityData.value.cities.slice(0, 10),
    axisLabel: { rotate: 30 }
  },
  yAxis: { type: 'value' },
  series: [{
    data: cityData.value.counts.slice(0, 10),
    type: 'bar',
    itemStyle: {
      color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: '#83bff6' },
        { offset: 0.5, color: '#188df0' },
        { offset: 1, color: '#188df0' }
      ])
    }
  }]
}))

// 使用柱状图替代词云图
const tagsChartOption = computed(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
  xAxis: {
    type: 'value'
  },
  yAxis: {
    type: 'category',
    data: tagsData.value.tags.slice(0, 10).reverse(),
    axisLabel: { interval: 0 }
  },
  series: [{
    data: tagsData.value.counts.slice(0, 10).reverse(),
    type: 'bar',
    itemStyle: {
      color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
        { offset: 0, color: '#91cc75' },
        { offset: 1, color: '#5470c6' }
      ])
    }
  }]
}))

const categoryChartOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: {
    orient: 'vertical',
    left: 'left'
  },
  series: [{
    type: 'pie',
    radius: ['40%', '70%'],
    avoidLabelOverlap: false,
    itemStyle: {
      borderRadius: 10,
      borderColor: '#fff',
      borderWidth: 2
    },
    label: {
      show: false,
      position: 'center'
    },
    emphasis: {
      label: {
        show: true,
        fontSize: 20,
        fontWeight: 'bold'
      }
    },
    labelLine: { show: false },
    data: categoryData.value.categories.map((cat, index) => ({
      name: cat,
      value: categoryData.value.counts[index]
    }))
  }]
}))

const salaryChartOption = computed(() => {
  const ranges = salaryData.value.salaryRanges || {}
  const data = [
    { name: '100以下', value: ranges['100以下'] || 0 },
    { name: '100-150', value: ranges['100-150'] || 0 },
    { name: '150-200', value: ranges['150-200'] || 0 },
    { name: '200-300', value: ranges['200-300'] || 0 },
    { name: '300以上', value: ranges['300以上'] || 0 }
  ]
  
  return {
    tooltip: { trigger: 'item' },
    legend: {
      orient: 'vertical',
      left: 'left'
    },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      avoidLabelOverlap: false,
      itemStyle: {
        borderRadius: 10,
        borderColor: '#fff',
        borderWidth: 2
      },
      label: {
        show: false,
        position: 'center'
      },
      emphasis: {
        label: {
          show: true,
          fontSize: 20,
          fontWeight: 'bold'
        }
      },
      labelLine: { show: false },
      data: data
    }]
  }
})

const loadData = async () => {
  try {
    const overviewRes = await analysisApi.getOverview()
    overview.value = overviewRes.data
    hotCities.value = overviewRes.data.hotCities || []

    const cityRes = await analysisApi.getCityDistribution()
    cityData.value = cityRes.data

    const tagsRes = await analysisApi.getHotTags()
    tagsData.value = tagsRes.data

    const categoryRes = await analysisApi.getCategoryDistribution()
    categoryData.value = categoryRes.data

    const salaryRes = await analysisApi.getSalaryAnalysis()
    salaryData.value = salaryRes.data
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.dashboard {
  padding: 20px;
}

.stats-row {
  margin-bottom: 20px;
}

.stat-card {
  display: flex;
  align-items: center;
  padding: 20px;
}

.stat-icon {
  width: 80px;
  height: 80px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 20px;
}

.stat-info {
  flex: 1;
}

.stat-value {
  font-size: 32px;
  font-weight: bold;
  color: #303133;
  margin-bottom: 8px;
}

.stat-label {
  font-size: 14px;
  color: #909399;
}

.charts-row {
  margin-bottom: 20px;
}

.chart-card {
  height: 400px;
}

.chart {
  width: 100%;
  height: 320px;
}

.card-header {
  font-weight: bold;
  font-size: 16px;
}

.city-tags-card {
  margin-top: 20px;
}

.city-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.city-tag {
  font-size: 14px;
  padding: 8px 16px;
}
</style>
