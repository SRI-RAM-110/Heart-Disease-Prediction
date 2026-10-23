document.addEventListener('DOMContentLoaded', async () => {
  if (!Auth.requireAdmin('/dashboard.html')) return;

  // 1. User Management Page
  if (document.getElementById('admin-users-tbody')) {
    await loadUsersTable();
  }

  // 2. All Predictions Management Page
  if (document.getElementById('admin-predictions-tbody')) {
    await loadAdminPredictionsTable();
  }

  // 3. Admin Overview / Dashboard Page
  if (document.getElementById('admin-stat-users') || document.getElementById('admin-recent-tbody')) {
    await loadDashboardOverview();
  }
});

async function loadDashboardOverview() {
  try {
    const [statsResult, healthResult] = await Promise.allSettled([
      ApiClient.get('/admin/statistics'),
      ApiClient.get('/admin/health')
    ]);

    if (statsResult.status === 'fulfilled' && statsResult.value) {
      const stats = statsResult.value;
      const elUsers = document.getElementById('admin-stat-users');
      if (elUsers) elUsers.textContent = stats.totalUsers || 0;

      const elPreds = document.getElementById('admin-stat-predictions');
      if (elPreds) elPreds.textContent = stats.totalPredictions || 0;

      const elDisease = document.getElementById('admin-stat-disease');
      if (elDisease) elDisease.textContent = stats.diseasePredictions || 0;

      const elRate = document.getElementById('admin-stat-rate');
      if (elRate) elRate.textContent = `${stats.diseasePrevalenceRate || 0}%`;

      if (document.getElementById('admin-recent-tbody') && stats.recentPredictions) {
        renderAdminRecentTable(stats.recentPredictions);
      }
    }

    if (healthResult.status === 'fulfilled' && healthResult.value) {
      renderHealthStatus(healthResult.value);
    }
  } catch (err) {
    console.error('Failed to load dashboard overview:', err);
  }
}

function renderHealthStatus(health) {
  const sbEl = document.getElementById('status-spring');
  const sbText = document.getElementById('status-spring-text');
  const dbEl = document.getElementById('status-mongo');
  const dbText = document.getElementById('status-mongo-text');
  const mlEl = document.getElementById('status-flask');
  const mlText = document.getElementById('status-flask-text');
  const modelEl = document.getElementById('status-model');
  const modelText = document.getElementById('status-model-text');

  if (sbEl && sbText) {
    sbEl.className = 'status-dot online';
    sbText.textContent = 'Online (v3.3.4)';
  }

  if (dbEl && dbText) {
    const isConnected = health.database === 'CONNECTED';
    dbEl.className = `status-dot ${isConnected ? 'online' : 'offline'}`;
    dbText.textContent = isConnected ? 'Connected (Atlas/Local)' : 'Disconnected';
  }

  if (mlEl && mlText && health.flaskMlService) {
    const isUp = health.flaskMlService.status === 'UP';
    mlEl.className = `status-dot ${isUp ? 'online' : 'offline'}`;
    mlText.textContent = isUp ? 'Online (Flask Port 5000)' : 'Offline';
  }

  if (modelEl && modelText && health.flaskMlService) {
    const isReady = health.flaskMlService.inferenceReady === true;
    modelEl.className = `status-dot ${isReady ? 'online' : 'offline'}`;
    modelText.textContent = isReady
      ? `Ready (18 features, ${health.flaskMlService.modelName || 'Gradient Boosting'})`
      : 'Not Ready';
  }
}

async function loadUsersTable() {
  const tbody = document.getElementById('admin-users-tbody');
  if (!tbody) return;

  try {
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-muted"><span class="spinner-border spinner-border-sm me-2"></span>Loading registered user accounts...</td></tr>`;
    const users = await ApiClient.get('/admin/users');
    if (!users || users.length === 0) {
      tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-muted">No users registered in the system.</td></tr>`;
      return;
    }

    tbody.innerHTML = users.map((u, idx) => {
      const isAdmin = u.role === 'ROLE_ADMIN' || u.role === 'ADMIN';
      const dateStr = u.createdAt ? new Date(u.createdAt).toLocaleDateString() : 'N/A';

      return `
        <tr>
          <td class="text-muted small">${idx + 1}</td>
          <td class="fw-bold text-white">${escapeHtml(u.name)}</td>
          <td style="color: #cbd5e1;">${escapeHtml(u.email)}</td>
          <td>
            <span class="badge ${isAdmin ? 'bg-danger' : 'bg-primary'}">
              ${isAdmin ? 'Administrator' : 'Clinical User'}
            </span>
          </td>
          <td class="text-end">
            ${!isAdmin ? `
            <button class="btn btn-sm btn-outline-danger" onclick="deleteUserAccount('${u.id}', '${escapeHtml(u.name)}')">
              <i class="bi bi-trash me-1"></i> Delete
            </button>
            ` : '<span class="badge" style="background-color: #1e293b; color: #94a3b8; border: 1px solid #334155;">Protected</span>'}
          </td>
        </tr>
      `;
    }).join('');
  } catch (err) {
    console.error('loadUsersTable error:', err);
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-danger"><i class="bi bi-exclamation-triangle me-1"></i> ${err.message}</td></tr>`;
  }
}

async function loadAdminPredictionsTable() {
  const tbody = document.getElementById('admin-predictions-tbody');
  if (!tbody) return;

  try {
    tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted"><span class="spinner-border spinner-border-sm me-2"></span>Loading audit records...</td></tr>`;
    const page = await ApiClient.get('/admin/predictions?size=50');
    const predictions = Array.isArray(page) ? page : (page?.content || []);

    if (predictions.length === 0) {
      tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted">No predictions logged yet. Perform an assessment from the <a href="/prediction.html" class="text-primary">Prediction Form</a>.</td></tr>`;
      return;
    }

    tbody.innerHTML = predictions.map(p => {
      const isHighRisk = p.prediction === 1 || (p.riskLevel && p.riskLevel.toLowerCase().includes('high'));
      const probStr = (p.probability !== null && p.probability !== undefined) ? `${(p.probability * 100).toFixed(1)}%` : 'N/A';
      const dateStr = p.createdAt ? new Date(p.createdAt).toLocaleString() : 'N/A';
      const ageVal = p.clinicalInputs?.age || 'N/A';

      return `
        <tr>
          <td class="fw-bold text-white">${escapeHtml(p.patientName || 'Anonymous Patient')}</td>
          <td style="color: #cbd5e1;">${ageVal} yrs</td>
          <td>
            <span class="badge ${isHighRisk ? 'badge-risk-high' : 'badge-risk-low'}">
              ${escapeHtml(p.label || (isHighRisk ? 'High Risk' : 'Low Risk'))}
            </span>
          </td>
          <td class="fw-bold ${isHighRisk ? 'text-danger' : 'text-success'}">${probStr}</td>
          <td>${p.userId ? '<span class="badge bg-secondary">Registered User</span>' : '<span class="badge" style="background-color: #1e293b; color: #cbd5e1; border: 1px solid #334155;">Guest</span>'}</td>
          <td class="text-muted small">${dateStr}</td>
          <td class="text-end">
            <a href="/result.html?id=${p.id}" class="btn btn-sm btn-outline-primary me-1" title="View Diagnostics">
              <i class="bi bi-eye"></i>
            </a>
            <button class="btn btn-sm btn-outline-secondary" onclick="ApiClient.downloadPdf('${p.id}')" title="Download Diagnostic PDF">
              <i class="bi bi-file-earmark-pdf"></i>
            </button>
          </td>
        </tr>
      `;
    }).join('');
  } catch (err) {
    console.error('loadAdminPredictionsTable error:', err);
    tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-danger"><i class="bi bi-exclamation-triangle me-1"></i> ${err.message}</td></tr>`;
  }
}

function renderAdminRecentTable(predictions) {
  const tbody = document.getElementById('admin-recent-tbody');
  if (!tbody) return;

  tbody.innerHTML = predictions.slice(0, 6).map(p => {
    const isHighRisk = p.prediction === 1;
    const probStr = p.probability !== null ? `${(p.probability * 100).toFixed(1)}%` : 'N/A';
    return `
      <tr>
        <td class="fw-bold">${escapeHtml(p.patientName)}</td>
        <td>
          <span class="badge ${isHighRisk ? 'badge-risk-high' : 'badge-risk-low'}">
            ${escapeHtml(p.label)}
          </span>
        </td>
        <td class="fw-bold ${isHighRisk ? 'text-danger' : 'text-success'}">${probStr}</td>
        <td class="text-end">
          <a href="/result.html?id=${p.id}" class="btn btn-sm btn-outline-primary">
            <i class="bi bi-eye"></i>
          </a>
        </td>
      </tr>
    `;
  }).join('');
}

window.deleteUserAccount = async function(userId, name) {
  if (!confirm(`Delete user account "${name}" and all associated prediction history?`)) {
    return;
  }

  try {
    await ApiClient.delete(`/admin/users/${userId}`);
    await loadUsersTable();
  } catch (err) {
    alert('Failed to delete user: ' + err.message);
  }
};

function escapeHtml(str) {
  if (!str) return '';
  const div = document.createElement('div');
  div.textContent = str;
  return div.innerHTML;
}
