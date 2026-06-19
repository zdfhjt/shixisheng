<template>
  <el-container class="layout-container">
    <el-aside width="220px" class="sidebar">
      <div class="logo">
        <el-icon size="32" color="#409EFF"><DataAnalysis /></el-icon>
        <span class="logo-text">实习僧分析</span>
      </div>
      <el-menu
        :default-active="$route.path"
        router
        class="menu"
        background-color="#001529"
        text-color="#fff"
        active-text-color="#409EFF"
      >
        <el-menu-item index="/">
          <el-icon><Odometer /></el-icon>
          <span>数据概览</span>
        </el-menu-item>
        <el-menu-item index="/city">
          <el-icon><MapLocation /></el-icon>
          <span>城市分析</span>
        </el-menu-item>
        <el-menu-item index="/salary">
          <el-icon><Money /></el-icon>
          <span>薪资分析</span>
        </el-menu-item>
        <el-menu-item index="/company">
          <el-icon><OfficeBuilding /></el-icon>
          <span>公司分析</span>
        </el-menu-item>
        <el-menu-item index="/jobs">
          <el-icon><Search /></el-icon>
          <span>职位搜索</span>
        </el-menu-item>
        <el-menu-item index="/manage">
          <el-icon><Setting /></el-icon>
          <span>数据管理</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    
    <el-container>
      <el-header class="header">
        <div class="header-left">
          <h2>{{ $route.name === 'Dashboard' ? '数据概览' : 
                $route.name === 'CityAnalysis' ? '城市分析' :
                $route.name === 'SalaryAnalysis' ? '薪资分析' :
                $route.name === 'CompanyAnalysis' ? '公司分析' :
                $route.name === 'JobSearch' ? '职位搜索' : '数据管理' }}</h2>
        </div>
        <div class="header-right">
          <el-button type="primary" @click="startCrawling" :loading="crawling">
            <el-icon><Refresh /></el-icon>
            更新数据
          </el-button>
        </div>
      </el-header>
      
      <el-main class="main-content">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { spiderApi } from '../api'

const crawling = ref(false)

const startCrawling = async () => {
  crawling.value = true
  try {
    await spiderApi.startCrawling()
    ElMessage.success('爬虫任务已启动，请稍后刷新页面查看数据')
  } catch (error) {
    ElMessage.error('启动爬虫失败: ' + error.message)
  } finally {
    crawling.value = false
  }
}
</script>

<style scoped>
.layout-container {
  height: 100vh;
}

.sidebar {
  background-color: #001529;
}

.logo {
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 16px;
  border-bottom: 1px solid rgba(255,255,255,0.1);
}

.logo-text {
  color: #fff;
  font-size: 18px;
  font-weight: 600;
  margin-left: 12px;
}

.menu {
  border-right: none;
}

.header {
  background-color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0,0,0,0.1);
}

.header h2 {
  margin: 0;
  color: #333;
}

.main-content {
  background-color: #f0f2f5;
  padding: 20px;
  overflow-y: auto;
}
</style>
