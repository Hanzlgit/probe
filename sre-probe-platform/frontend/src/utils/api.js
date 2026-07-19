const BASE_URL = '/api'

function getToken() {
  return sessionStorage.getItem('token')
}

async function request(path, options = {}) {
  const token = getToken()
  const headers = {
    'Content-Type': 'application/json',
    ...options.headers
  }

  if (token) {
    headers['Authorization'] = `Bearer ${token}`
  }

  const response = await fetch(`${BASE_URL}${path}`, {
    ...options,
    headers
  })

  // 204 No Content — no body to parse
  if (response.status === 204) {
    return null
  }

  const data = await response.json()

  if (!response.ok) {
    const error = new Error(data.error || `Request failed with status ${response.status}`)
    error.status = response.status
    error.data = data
    throw error
  }

  return data
}

export const api = {
  // ── Auth ────────────────────────────────────────────────────────────

  login(username, password) {
    return request('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password })
    })
  },

  me() {
    return request('/auth/me', { method: 'GET' })
  },

  // ── Probe targets ───────────────────────────────────────────────────

  listTargets(page = 0, size = 20) {
    return request(`/probe-targets?page=${page}&size=${size}`, { method: 'GET' })
  },

  getTarget(targetId) {
    return request(`/probe-targets/${targetId}`, { method: 'GET' })
  },

  createTarget(data) {
    return request('/probe-targets', {
      method: 'POST',
      body: JSON.stringify(data)
    })
  },

  updateTarget(targetId, data) {
    return request(`/probe-targets/${targetId}`, {
      method: 'PUT',
      body: JSON.stringify(data)
    })
  },

  toggleTarget(targetId, enabled) {
    return request(`/probe-targets/${targetId}/enable`, {
      method: 'PATCH',
      body: JSON.stringify({ enabled })
    })
  },

  deleteTarget(targetId) {
    return request(`/probe-targets/${targetId}`, { method: 'DELETE' })
  },

  runTarget(targetId) {
    return request(`/probe-targets/${targetId}/run`, { method: 'POST' })
  },

  // ── Results ──────────────────────────────────────────────────────────

  listResults(targetId, page = 0, size = 20) {
    let path = `/probe-results?page=${page}&size=${size}`
    if (targetId) path += `&targetId=${targetId}`
    return request(path, { method: 'GET' })
  }
}
