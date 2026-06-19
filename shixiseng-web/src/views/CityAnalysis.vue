<template>
  <div class="city-analysis">
    <el-row :gutter="20">
      <el-col :span="16">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>全国实习职位城市分布TOP20</span>
            </div>
          </template>
          <v-chart class="map-chart" :option="cityBarOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>城市排名TOP15</span>
            </div>
          </template>
          <div class="city-rank">
            <div
              v-for="(city, index) in cityList.slice(0, 15)"
              :key="city.name"
              class="rank-item"
            >
              <span class="rank-num" :class="{ 'top3': index < 3 }">{{ index + 1 }}</span>
              <span class="rank-name">{{ city.name }}</span>
              <span class="rank-count">{{ city.value }}个职位</span>
              <el-progress
                :percentage="(city.value / maxCount) * 100"
                :show-text="false"
                :stroke-width="8"
              />
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="chart-row">
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>各城市平均薪资对比</span>
            </div>
          </template>
          <v-chart class="chart" :option="salaryOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>工作天数要求分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="workDaysOption" autoresize />
        </el-card>
      </el-col>
    </el-row>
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

const cityData = ref({ cities: [], counts: [] })
const salaryData = ref({ cityAvgSalary: {} })
const workDaysData = ref({ days: [], counts: [] })

const cityList = computed(() => {
  return cityData.value.cities.map((name, i) => ({
    name,
    value: cityData.value.counts[i] || 0
  })).sort((a, b) => b.value - a.value)
})

const maxCount = computed(() => {
  return Math.max(...cityData.value.counts, 1)
})

// 使用柱状图替代地图
const cityBarOption = computed(() => {
  const sortedData = cityList.value.slice(0, 20)
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' }
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: sortedData.map(c => c.name),
      axisLabel: { rotate: 45 }
    },
    yAxis: { type: 'value', name: '职位数量' },
    series: [{
      data: sortedData.map(c => c.value),
      type: 'bar',
      itemStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#83bff6' },
          { offset: 0.5, color: '#188df0' },
          { offset: 1, color: '#188df0' }
        ])
      }
    }]
  }
})

const salaryOption = computed(() => {
  const entries = Object.entries(salaryData.value.cityAvgSalary || {})
    .sort((a, b) => b[1] - a[1])
    .slice(0, 10)
  
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'value', name: '元/天' },
    yAxis: {
      type: 'category',
      data: entries.map(e => e[0]),
      axisLabel: { rotate: 0 }
    },
    series: [{
      type: 'bar',
      data: entries.map(e => e[1]),
      itemStyle: {
        color: new echarts.graphic.LinearGradient(1, 0, 0, 0, [
          { offset: 0, color: '#83bff6' },
          { offset: 0.5, color: '#188df0' },
          { offset: 1, color: '#188df0' }
        ])
      }
    }]
  }
})

const workDaysOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { top: '5%', left: 'center' },
  series: [{
    name: '工作天数',
    type: 'pie',
    radius: ['40%', '70%'],
    avoidLabelOverlap: false,
    itemStyle: {
      borderRadius: 10,
      borderColor: '#fff',
      borderWidth: 2
    },
    label: { show: false, position: 'center' },
    emphasis: {
      label: { show: true, fontSize: 20, fontWeight: 'bold' }
    },
    data: workDaysData.value.days.map((day, i) => ({
      name: day + '天/周',
      value: workDaysData.value.counts[i]
    }))
  }]
}))

const loadData = async () => {
  try {
    const [cityRes, salaryRes, workDaysRes] = await Promise.all([
      analysisApi.getCityDistribution(),
      analysisApi.getSalaryAnalysis(),
      analysisApi.getWorkDaysAnalysis()
    ])
    cityData.value = cityRes.data
    salaryData.value = salaryRes.data
    workDaysData.value = workDaysRes.data
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

onMounted(loadData)
</script>

<style scoped>
.city-analysis {
  padding-bottom: 20px;
}

.card-header {
  font-size: 16px;
  font-weight: bold;
}

.map-chart {
  height: 500px;
}

.city-rank {
  max-height: 500px;
  overflow-y: auto;
}

.rank-item {
  display: flex;
  align-items: center;
  padding: 12px 0;
  border-bottom: 1px solid #eee;
}

.rank-num {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  margin-right: 12px;
}

.rank-num.top3 {
  background: #409EFF;
  color: #fff;
}

.rank-name {
  flex: 1;
  font-size: 14px;
}

.rank-count {
  font-size: 12px;
  color: #999;
  margin-right: 12px;
}

.chart-row {
  margin-top: 20px;
}

.chart {
  height: 350px;
}
</style>
