<template>
  <div class="targets-page">
    <!-- Header -->
    <div class="page-header">
      <h2>探测目标管理</h2>
      <el-button type="primary" @click="openCreateDialog">
        <el-icon><Plus /></el-icon>
        新建目标
      </el-button>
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
      <p>正在加载探测目标...</p>
    </div>

    <!-- Empty -->
    <el-empty
      v-else-if="!loading && targets.length === 0 && !loadError"
      description="暂无探测目标，点击上方按钮创建第一个"
    />

    <!-- Target Table -->
    <el-table
      v-else
      :data="targets"
      border
      stripe
      style="width: 100%"
      v-loading="tableLoading"
    >
      <el-table-column prop="name" label="名称" min-width="150" />
      <el-table-column label="URL" min-width="220">
        <template #default="{ row }">
          <span class="url-cell" :title="row.url">{{ row.url }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="intervalSeconds" label="间隔(秒)" width="90" align="center" />
      <el-table-column prop="timeoutMillis" label="超时(ms)" width="90" align="center" />
      <el-table-column label="期望状态码" width="120" align="center">
        <template #default="{ row }">
          {{ row.expectedStatusMin }}–{{ row.expectedStatusMax }}
        </template>
      </el-table-column>
      <el-table-column label="启用" width="70" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.enabled"
            @change="(val) => handleToggle(row, val)"
            :loading="row._toggling"
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" align="center" fixed="right">
        <template #default="{ row }">
          <el-button type="success" link size="small" @click="handleRun(row)" :loading="row._running">
            立即执行
          </el-button>
          <el-button type="primary" link size="small" @click="openEditDialog(row)">
            编辑
          </el-button>
          <el-button type="danger" link size="small" @click="handleDelete(row)">
            删除
          </el-button>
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
        @current-change="loadTargets"
      />
    </div>

    <!-- Create / Edit Dialog -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingTarget ? '编辑探测目标' : '新建探测目标'"
      width="560px"
      :close-on-click-modal="false"
      @close="resetForm"
    >
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="120px"
        label-position="left"
        :disabled="submitting"
      >
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：生产环境首页检查" />
        </el-form-item>

        <el-form-item label="URL" prop="url">
          <el-input v-model="form.url" placeholder="https://example.com/health" />
        </el-form-item>

        <el-form-item label="探测间隔(秒)" prop="intervalSeconds">
          <el-input-number
            v-model="form.intervalSeconds"
            :min="1"
            :max="3600"
            style="width: 200px"
          />
        </el-form-item>

        <el-form-item label="超时(毫秒)" prop="timeoutMillis">
          <el-input-number
            v-model="form.timeoutMillis"
            :min="1"
            :max="30000"
            step="100"
            style="width: 200px"
          />
        </el-form-item>

        <el-form-item label="期望状态码范围" prop="expectedStatusMin">
          <el-input-number
            v-model="form.expectedStatusMin"
            :min="100"
            :max="599"
            style="width: 120px"
          />
          <span style="margin: 0 8px; color: #909399">—</span>
          <el-input-number
            v-model="form.expectedStatusMax"
            :min="100"
            :max="599"
            style="width: 120px"
          />
        </el-form-item>

        <!-- Submission error -->
        <el-alert
          v-if="submitError"
          :title="submitError"
          type="error"
          show-icon
          :closable="false"
          style="margin-bottom: 8px"
        />
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false" :disabled="submitting">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">
          {{ editingTarget ? '保存' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Loading } from '@element-plus/icons-vue'
import { api } from '../utils/api'

// ── State ─────────────────────────────────────────────────────────────

const targets = ref([])
const total = ref(0)
const pageSize = 20
const currentPage = ref(1)
const loading = ref(true)
const tableLoading = ref(false)
const loadError = ref(null)

// Dialog state
const dialogVisible = ref(false)
const editingTarget = ref(null)
const submitting = ref(false)
const submitError = ref(null)
const formRef = ref(null)

const defaultForm = () => ({
  name: '',
  url: '',
  intervalSeconds: 30,
  timeoutMillis: 2000,
  expectedStatusMin: 200,
  expectedStatusMax: 299
})

const form = reactive(defaultForm())

const formRules = {
  name: [{ required: true, message: '请输入目标名称', trigger: 'blur' }],
  url: [{ required: true, message: '请输入 URL', trigger: 'blur' }],
  intervalSeconds: [{ required: true, message: '请输入探测间隔', trigger: 'blur' }],
  timeoutMillis: [{ required: true, message: '请输入超时时间', trigger: 'blur' }]
}

// ── Load targets ──────────────────────────────────────────────────────

async function loadTargets(page = 1) {
  tableLoading.value = true
  loadError.value = null

  try {
    const data = await api.listTargets(page - 1, pageSize)
    targets.value = data.content || []
    total.value = data.totalElements || 0
  } catch (e) {
    loadError.value = e.data?.error || '加载探测目标失败，请稍后重试'
    targets.value = []
  } finally {
    loading.value = false
    tableLoading.value = false
  }
}

onMounted(() => {
  loadTargets()
})

// ── Create / Edit dialog ──────────────────────────────────────────────

function openCreateDialog() {
  editingTarget.value = null
  Object.assign(form, defaultForm())
  submitError.value = null
  dialogVisible.value = true
}

function openEditDialog(target) {
  editingTarget.value = target
  form.name = target.name
  form.url = target.url
  form.intervalSeconds = target.intervalSeconds
  form.timeoutMillis = target.timeoutMillis
  form.expectedStatusMin = target.expectedStatusMin
  form.expectedStatusMax = target.expectedStatusMax
  submitError.value = null
  dialogVisible.value = true
}

function resetForm() {
  editingTarget.value = null
  submitError.value = null
  formRef.value?.resetFields()
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  submitError.value = null

  try {
    if (editingTarget.value) {
      const updated = await api.updateTarget(editingTarget.value.targetId, { ...form })
      const idx = targets.value.findIndex(t => t.targetId === editingTarget.value.targetId)
      if (idx !== -1) targets.value[idx] = updated
      ElMessage.success('目标已更新')
    } else {
      const created = await api.createTarget({ ...form })
      targets.value.unshift(created)
      total.value++
      ElMessage.success('目标已创建')
    }
    dialogVisible.value = false
  } catch (e) {
    submitError.value = e.data?.error || '操作失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

// ── Toggle enabled ────────────────────────────────────────────────────

async function handleToggle(target, enabled) {
  target._toggling = true
  try {
    const updated = await api.toggleTarget(target.targetId, enabled)
    const idx = targets.value.findIndex(t => t.targetId === target.targetId)
    if (idx !== -1) targets.value[idx] = updated
    ElMessage.success(enabled ? '探测已启用' : '探测已停用')
  } catch (e) {
    ElMessage.error(e.data?.error || '操作失败')
  } finally {
    target._toggling = false
  }
}

// ── Run now ───────────────────────────────────────────────────────────

async function handleRun(target) {
  target._running = true
  try {
    const result = await api.runTarget(target.targetId)
    ElMessage.success(`探测已提交，执行ID: ${result.executionId}`)
  } catch (e) {
    ElMessage.error(e.data?.error || '执行失败')
  } finally {
    target._running = false
  }
}

// ── Delete ────────────────────────────────────────────────────────────

async function handleDelete(target) {
  try {
    await ElMessageBox.confirm(
      `确定要删除探测目标「${target.name}」吗？此操作不可恢复。`,
      '确认删除',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch {
    return // User cancelled
  }

  try {
    await api.deleteTarget(target.targetId)
    targets.value = targets.value.filter(t => t.targetId !== target.targetId)
    total.value = Math.max(0, total.value - 1)
    ElMessage.success('目标已删除')
  } catch (e) {
    ElMessage.error(e.data?.error || '删除失败')
  }
}
</script>

<style scoped>
.targets-page {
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

.url-cell {
  display: inline-block;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: monospace;
  font-size: 13px;
}

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
