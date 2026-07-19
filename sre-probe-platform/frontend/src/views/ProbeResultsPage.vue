<template>
  <div class="results-page">
    <div class="page-header">
      <h2>探测结果</h2>
    </div>

    <!-- Service Error -->
    <el-alert
      v-if="loadError"
      :title="loadError"
      type="error"
      show-icon
      :closable="false"
      style="margin-bottom: 16px"
    />

    <!-- Loading -->
    <div v-if="loading" class="status-center">
      <el-icon class="is-loading" :size="32"><Loading /></el-icon>
      <p>正在加载探测结果...</p>
    </div>

    <!-- Empty -->
    <el-empty
      v-else-if="!loading && results.length === 0 && !loadError"
      description="暂无探测结果"
    />

    <!-- Results Table -->
    <el-table
      v-else
      :data="results"
      border
      stripe
      style="width: 100%"
      v-loading="tableLoading"
    >
      <el-table-column label="执行ID" width="220">
        <template #default="{ row }">
          <span class="mono-cell" :title="row.executionId">
            {{ row.executionId.substring(0, 8) }}...
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="targetName" label="目标" min-width="120" />
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag
            :type="statusTagType(row.targetStatus)"
            size="small"
            effect="dark"
          >
            {{ row.targetStatus }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="HTTP 状态码" width="110" align="center">
        <template #default="{ row }">
          <span v-if="row.httpStatusCode != null">{{ row.httpStatusCode }}</span>
          <span v-else class="text-muted">—</span>
        </template>
      </el-table-column>
      <el-table-column label="耗时(ms)" width="90" align="center">
        <template #default="{ row }">
          {{ row.durationMs }}
        </template>
      </el-table-column>
      <el-table-column label="错误类型" width="140" align="center">
        <template #default="{ row }">
          <span v-if="row.errorType" class="error-type">{{ row.errorType }}</span>
          <span v-else class="text-muted">—</span>
        </template>
      </el-table-column>
      <el-table-column label="执行时间" width="180" align="center">
        <template #default="{ row }">
          {{ formatTime(row.createdAt) }}
        </template>
      </el-table-column>
    </el-table>

    <!-- Pagination -->
    <div v-if="total > pageSize" class="pagination-wrap">
      <el-pagination
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="loadResults"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import { api } from '../utils/api'

// ── Props ──────────────────────────────────────────────────────────────

const props = defineProps({
  targetId: { type: String, default: null }
})

// ── State ──────────────────────────────────────────────────────────────

const results = ref([])
const total = ref(0)
const pageSize = 20
const currentPage = ref(1)
const loading = ref(true)
const tableLoading = ref(false)
const loadError = ref(null)

// ── Load results ───────────────────────────────────────────────────────

async function loadResults(page = 1) {
  tableLoading.value = true
  loadError.value = null

  try {
    const data = await api.listResults(props.targetId || null, page - 1, pageSize)
    results.value = data.content || []
    total.value = data.totalElements || 0
  } catch (e) {
    loadError.value = e.data?.error || '加载探测结果失败，请稍后重试'
    results.value = []
  } finally {
    loading.value = false
    tableLoading.value = false
  }
}

onMounted(() => {
  loadResults()
})

// ── Helpers ────────────────────────────────────────────────────────────

function statusTagType(status) {
  switch (status) {
    case 'UP': return 'success'
    case 'DOWN': return 'warning'
    case 'ERROR': return 'danger'
    default: return 'info'
  }
}

function formatTime(iso) {
  if (!iso) return '—'
  try {
    const d = new Date(iso)
    return d.toLocaleString()
  } catch {
    return iso
  }
}
</script>

<style scoped>
.results-page {
  padding: 0;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-header h2 {
  margin: 0;
  font-size: 20px;
  color: #303133;
}

.status-center {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 48px 0;
  color: #909399;
}

.mono-cell {
  font-family: monospace;
  font-size: 13px;
}

.text-muted {
  color: #c0c4cc;
}

.error-type {
  color: #f56c6c;
  font-weight: 500;
}

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
