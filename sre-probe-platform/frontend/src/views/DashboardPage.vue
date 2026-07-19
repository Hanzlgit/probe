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

      <el-container>
        <!-- Sidebar -->
        <el-aside width="200px" class="sidebar">
          <el-menu
            :default-active="activeMenu"
            router
            background-color="#304156"
            text-color="#bfcbd9"
            active-text-color="#409eff"
          >
            <el-menu-item index="/">
              <el-icon><HomeFilled /></el-icon>
              <span>控制台</span>
            </el-menu-item>
            <el-menu-item index="/targets">
              <el-icon><Aim /></el-icon>
              <span>探测目标</span>
            </el-menu-item>
            <el-menu-item index="/results">
              <el-icon><List /></el-icon>
              <span>探测结果</span>
            </el-menu-item>
          </el-menu>
        </el-aside>

        <el-main>
          <router-view />
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { HomeFilled, Aim, List } from '@element-plus/icons-vue'
import { api } from '../utils/api'

const router = useRouter()
const route = useRoute()
const username = ref('')

const activeMenu = computed(() => route.path)

onMounted(async () => {
  try {
    const data = await api.me()
    username.value = data.username
  } catch (e) {
    // Token expired or invalid — redirect to login
    router.push('/login')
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

.sidebar {
  background: #304156;
  min-height: calc(100vh - 60px);
}

.el-menu {
  border-right: none;
}

.el-main {
  background: #f5f7fa;
  padding: 24px;
}
</style>
