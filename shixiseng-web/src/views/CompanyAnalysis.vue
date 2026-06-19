<template>
  <div class="company-analysis">
    <el-row :gutter="20">
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>公司规模分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="scaleOption" autoresize />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>行业分布</span>
            </div>
          </template>
          <v-chart class="chart" :option="industryOption" autoresize />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="chart-row">
      <el-col :span="24">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>热门行业TOP10</span>
            </div>
          </template>
          <v-chart class="bar-chart" :option="industryBarOption" autoresize />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" class="chart-row">
      <el-col :span="24">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>公司统计概览</span>
            </div>
          </template>
          <el-table :data="companyStats" style="width: 100%">
            <el-table-column prop="name" label="统计项" />
            <el-table-column prop="value" label="数值" />
            <el-table-column prop="desc" label="说明" />
          </el-table>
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

const scaleData = ref({ scales: [], counts: [] })
const industryData = ref({ industries: [], counts: [] })
const companyStats = ref([])

const scaleOption = computed(() => ({
  tooltip: { trigger: 'item' },
  legend: { orient: 'vertical', left: 'left' },
  series: [{
    type: 'pie',
    radius: ['40%', '70%'],
    center: ['60%', '50%'],
    itemStyle: {
      borderRadius: 10,
      borderColor: '#fff',
      borderWidth: 2
    },
    data: scaleData.value.scales.map((scale, i) => ({
      name: scale,
      value: scaleData.value.counts[i]
    }))
  }]
}))

const industryOption = computed(() => ({
  tooltip: { trigger: 'item' },
  series: [{
    type: 'pie',
    radius: '60%',
    data: industryData.value.industries.slice(0, 8).map((ind, i) => ({
      name: ind,
      value: industryData.value.counts[i]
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

const industryBarOption = computed(() => {
  const sorted = industryData.value.industries
    .map((ind, i) => ({ name: ind, value: industryData.value.counts[i] }))
    .sort((a, b) => b.value - a.value)
    .slice(0, 10)
  
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: {
      type: 'value',
      name: '公司数'
    },
    yAxis: {
      type: 'category',
      data: sorted.map(s => s.name),
      axisLabel: { rotate: 0 }
    },
    series: [{
      type: 'bar',
      data: sorted.map(s => s.value),
      itemStyle: {
        color: new echarts.graphic.LinearGradient(1, 0, 0, 0, [
          { offset: 0, color: '#91cc75' },
          { offset: 1, color: '#5470c6' }
        ])
      }
    }]
  }
})

const loadData = async () => {
  try {
    const [scaleRes, industryRes] = await Promise.all([
      analysisApi.getCompanyScaleAnalysis(),
      analysisApi.getIndustryAnalysis()
    ])
    scaleData.value = scaleRes.data
    industryData.value = industryRes.data
    
    // 生成统计表格数据
    const totalCompanies = scaleRes.data.counts.reduce((a, b) => a + b, 0)
    const totalIndustries = industryRes.data.industries.length
    const maxScale = scaleRes.data.scales[scaleRes.data.counts.indexOf(Math.max(...scaleRes.data.counts))]
    const maxIndustry = industryRes.data.industries[industryRes.data.counts.indexOf(Math.max(...industryRes.data.counts))]
    
    companyStats.value = [
      { name: '公司总数', value: totalCompanies, desc: '系统中记录的所有公司数量' },
      { name: '行业种类', value: totalIndustries, desc: '覆盖的不同行业数量' },
      { name: '最常见规模', value: maxScale || '-', desc: '公司数量最多的规模类型' },
      { name: '最热门行业', value: maxIndustry || '-', desc: '公司数量最多的行业' }
    ]
  } catch (error) {
    console.error('加载数据失败:', error)
  }
}

onMounted(loadData)
</script>

<style scoped>
.company-analysis {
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

.bar-chart {
  height: 400px;
}
</style>
