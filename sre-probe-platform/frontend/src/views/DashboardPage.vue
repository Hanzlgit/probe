<template>
  <div class="dashboard-container">
    <el-container>
      <el-header class="dashboard-header">
        <h1>SRE Probe Platform</h1>
        <div class="header-right">
          <span class="username">{{ username }}</span>
          <el-button type="danger" plain size="small" @click="handleLogout">
            退出登录
          </el-button>
        </div>
      </el-header>

      <el-main>
        <el-card>
          <template #header>
            <span>控制台</span>
          </template>
          <div v-if="loading" class="status-loading">
            <el-icon class="is-loading"><Loading /></el-icon>
            <span>正在加载...</span>
          </div>
          <div v-else-if="error" class="status-error">
            <el-tag type="danger">加载失败</el-tag>
            <p>{{ error }}</p>
          </div>
          <div v-else>
            <p>欢迎回来，<strong>{{ username }}</strong></p>
            <p>您已成功登录平台。探测目标管理功能即将上线。</p>
          </div>
        </el-card>
      </el-main>
    </el-container>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Loading } from '@element-plus/icons-vue'
import { api } from '../utils/api'

const router = useRouter()
const username = ref('')
const loading = ref(true)
const error = ref(null)

onMounted(async () => {
  try {
    const data = await api.me()
    username.value = data.username
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
})

function handleLogout() {
  sessionStorage.removeItem('token')
  router.push('/login')
}
</script>

<style scoped>
.dashboard-container {
  min-height: 100vh;
  background: #f5f7fa;
}

.dashboard-header {
  background: #409eff;
  color: white;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
}

.dashboard-header h1 {
  margin: 0;
  font-size: 20px;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.username {
  font-size: 14px;
}

.status-loading, .status-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 24px 0;
}
</style>
