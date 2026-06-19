<template>
  <div class="salary-analysis">
    <el-row :gutter="20">
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>薪资区间分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="salaryRangeOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>各城市平均薪资对比TOP10</span>
            </div>
          </template>
          <v-chart class="chart" :option="citySalaryOption" autoresize />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="chart-row">
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>实习时长分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="monthsOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>薪资统计概览</span>
            </div>
          </template>
          <div class="salary-stats">
            <div class="stat-item">
              <div class="stat-title">最高日薪</div>
              <div class="stat-value highlight">{{ stats.maxSalary }}元</div>
            </div>
            <div class="stat-item">
              <div class="stat-title">最低日薪</div>
              <div class="stat-value">{{ stats.minSalary }}元</div>
            </div>
            <div class="stat-item">
              <div class="stat-title">平均日薪</div>
              <div class="stat-value primary">{{ stats.avgSalary }}元</div>
            </div>
            <div class="stat-item">
              <div class="stat-title">中位数日薪</div>
              <div class="stat-value">{{ stats.medianSalary }}元</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import * as echarts from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, PieChart, LineChart } from 'echarts/charts'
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
  LineChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent
])

const salaryData = ref({ salaryRanges: {}, cityAvgSalary: {} })
const monthsData = ref({ months: [], counts: [] })
const stats = ref({
  maxSalary: 0,
  minSalary: 0,
  avgSalary: 0,
  medianSalary: 0
})

const salaryRangeOption = computed(() => ({
  tooltip: {
    trigger: 'item',
    formatter: '{b}: {c} ({d}%)'
  },
  legend: {
    orient: 'vertical',
    left: 'left'
  },
  series: [{
    name: '薪资区间',
    type: 'pie',
    radius: ['40%', '70%'],
    center: ['60%', '50%'],
    itemStyle: {
      borderRadius: 10,
      borderColor: '#fff',
      borderWidth: 2
    },
    data: Object.entries(salaryData.value.salaryRanges || {}).map(([name, value]) => ({
      name,
      value
    })),
    emphasis: {
      itemStyle: {
        shadowBlur: 10,
        shadowOffsetX: 0,
        shadowColor: 'rgba(0, 0, 0, 0.5)'
      }
    }
  }]
}))

const citySalaryOption = computed(() => {
  const entries = Object.entries(salaryData.value.cityAvgSalary || {})
    .sort((a, b) => b[1] - a[1])
    .slice(0, 10)
  
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: '{b}: {c}元/天'
    },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: entries.map(e => e[0]),
      axisLabel: { rotate: 30 }
    },
    yAxis: {
      type: 'value',
      name: '元/天'
    },
    series: [{
      data: entries.map(e => e[1]),
      type: 'bar',
      itemStyle: {
        color: function(params) {
          const colors = ['#5470c6', '#91cc75', '#fac858', '#ee6666', '#73c0de']
          return colors[params.dataIndex % colors.length]
        }
      }
    }]
  }
})

const monthsOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
  xAxis: {
    type: 'category',
    data: monthsData.value.months.map(m => m + '个月'),
    boundaryGap: false
  },
  yAxis: { type: 'value', name: '职位数' },
  series: [{
    data: monthsData.value.counts,
    type: 'line',
    smooth: true,
    areaStyle: {
      color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: 'rgba(84, 112, 198, 0.8)' },
        { offset: 1, color: 'rgba(84, 112, 198, 0.1)' }
      ])
    },
    itemStyle: { color: '#5470c6' }
  }]
}))

const loadData = async () => {
  try {
    const [salaryRes, monthsRes] = await Promise.all([
      analysisApi.getSalaryAnalysis(),
      analysisApi.getInternshipMonthsAnalysis()
    ])
    salaryData.value = salaryRes.data
    monthsData.value = monthsRes.data
    
    // 使用后端返回的统计数据
    const salaryStats = salaryRes.data.salaryStats || {}
    stats.value.maxSalary = salaryStats.maxSalary || 0
    stats.value.minSalary = salaryStats.minSalary || 0
    stats.value.avgSalary = salaryStats.avgSalary || 0
    stats.value.medianSalary = salaryStats.medianSalary || 0
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

onMounted(loadData)
</script>

<style scoped>
.salary-analysis {
  padding-bottom: 20px;
}

.card-header {
  font-size: 16px;
  font-weight: bold;
}

.chart-row {
  margin-top: 20px;
}

.chart {
  height: 350px;
}

.salary-stats {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 30px;
  padding: 20px;
}

.stat-item {
  text-align: center;
  padding: 20px;
  background: #f5f7fa;
  border-radius: 8px;
}

.stat-title {
  font-size: 14px;
  color: #666;
  margin-bottom: 10px;
}

.stat-value {
  font-size: 28px;
  font-weight: bold;
  color: #333;
}

.stat-value.highlight {
  color: #f56c6c;
}

.stat-value.primary {
  color: #409eff;
}
</style>
