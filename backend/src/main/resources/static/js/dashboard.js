/**
 * User Dashboard Controller
 */

document.addEventListener('DOMContentLoaded', async () => {
  if (!Auth.requireAuth('/login.html')) return;

  const user = Auth.getUser();
  const welcomeEl = document.getElementById('user-welcome-name');
  if (welcomeEl && user) {
    welcomeEl.textContent = user.name;
  }

  await loadDashboardData();
});

async function loadDashboardData() {
  try {
    // 1. Load User Stats
    const stats = await ApiClient.get('/users/dashboard');
    document.getElementById('stat-total').textContent = stats.totalPredictions || 0;
    document.getElementById('stat-high-risk').textContent = stats.diseasePredictions || 0;
    document.getElementById('stat-low-risk').textContent = stats.noDiseasePredictions || 0;
    document.getElementById('stat-rate').textContent = `${stats.diseasePrevalenceRate || 0}%`;

    // 2. Load Recent Predictions
    const page = await ApiClient.get('/predictions?size=5');
    renderRecentTable(page.content || []);

  } catch (err) {
    console.error('Error loading dashboard data:', err);
  }
}

function renderRecentTable(predictions) {
  const tbody = document.getElementById('recent-predictions-tbody');
  if (!tbody) return;

  if (predictions.length === 0) {
    tbody.innerHTML = `
      <tr>
        <td colspan="6" class="text-center py-4 text-muted">
          <i class="bi bi-inbox fs-3 d-block mb-2 text-secondary"></i>
          No predictions recorded yet. 
          <a href="/prediction.html" class="fw-bold ms-1">Start a new clinical assessment</a>.
        </td>
      </tr>
    `;
    return;
  }

  tbody.innerHTML = predictions.map(p => {
    const isHighRisk = p.prediction === 1;
    const dateStr = p.createdAt ? new Date(p.createdAt).toLocaleDateString() : 'N/A';
    const probStr = p.probability !== null ? `${(p.probability * 100).toFixed(1)}%` : 'N/A';

    return `
      <tr>
        <td class="fw-bold">${escapeHtml(p.patientName)}</td>
        <td>${p.clinicalInputs?.age || 'N/A'} yrs (${p.clinicalInputs?.sex === 1 ? 'M' : 'F'})</td>
        <td>
          <span class="badge ${isHighRisk ? 'badge-risk-high' : 'badge-risk-low'}">
            <i class="bi bi-${isHighRisk ? 'exclamation-circle' : 'check-circle'} me-1"></i>
            ${escapeHtml(p.label)}
          </span>
        </td>
        <td class="fw-bold ${isHighRisk ? 'text-danger' : 'text-success'}">${probStr}</td>
        <td class="text-muted small">${dateStr}</td>
        <td class="text-end">
          <a href="/result.html?id=${p.id}" class="btn btn-sm btn-outline-primary me-1" title="View Full Analysis">
            <i class="bi bi-eye"></i>
          </a>
          <button class="btn btn-sm btn-outline-secondary" onclick="ApiClient.downloadPdf('${p.id}')" title="Download PDF Report">
            <i class="bi bi-file-earmark-pdf"></i>
          </button>
        </td>
      </tr>
    `;
  }).join('');
}

function escapeHtml(str) {
  if (!str) return '';
  const div = document.createElement('div');
  div.textContent = str;
  return div.innerHTML;
}
