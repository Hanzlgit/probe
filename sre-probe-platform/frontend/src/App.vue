<template>
  <div class="app-container">
    <el-container>
      <el-header>
        <h1>SRE Probe Platform</h1>
      </el-header>
      <el-main>
        <el-card class="status-card">
          <template #header>
            <span>API 健康状态</span>
          </template>
          <div v-if="loading" class="status-loading">
            <el-icon class="is-loading"><Loading /></el-icon>
            <span>正在检查...</span>
          </div>
          <div v-else-if="error" class="status-error">
            <el-tag type="danger" size="large">API 不可访问</el-tag>
            <p class="error-detail">{{ error }}</p>
          </div>
          <div v-else class="status-ok">
            <el-tag type="success" size="large">API 正常</el-tag>
            <p>{{ healthData }}</p>
          </div>
        </el-card>
      </el-main>
    </el-container>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Loading } from '@element-plus/icons-vue'

const loading = ref(true)
const error = ref(null)
const healthData = ref(null)

async function checkHealth() {
  loading.value = true
  error.value = null
  try {
    const response = await fetch('/api/actuator/health')
    const data = await response.json()
    healthData.value = JSON.stringify(data)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  checkHealth()
})
</script>

<style>
body {
  margin: 0;
  background: #f5f7fa;
}
.app-container {
  min-height: 100vh;
}
.el-header {
  background: #409eff;
  color: white;
  display: flex;
  align-items: center;
  padding: 0 24px;
}
.el-header h1 {
  margin: 0;
  font-size: 20px;
}
.status-card {
  max-width: 500px;
  margin: 40px auto;
}
.status-loading, .status-error, .status-ok {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 16px 0;
}
.error-detail {
  color: #909399;
  font-size: 14px;
}
</style>
