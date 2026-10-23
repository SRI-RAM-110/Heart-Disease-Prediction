/**
 * Prediction History Controller with Search, Filter & Pagination
 */

let currentPage = 0;
const pageSize = 10;
let currentSearch = '';
let currentRiskFilter = 'ALL';

document.addEventListener('DOMContentLoaded', async () => {
  if (!Auth.requireAuth('/login.html')) return;

  const searchInput = document.getElementById('search-input');
  const riskFilter = document.getElementById('risk-filter');

  let debounceTimer = null;
  if (searchInput) {
    searchInput.addEventListener('input', () => {
      clearTimeout(debounceTimer);
      debounceTimer = setTimeout(() => {
        currentSearch = searchInput.value.trim();
        currentPage = 0;
        loadHistory();
      }, 350);
    });
  }

  if (riskFilter) {
    riskFilter.addEventListener('change', () => {
      currentRiskFilter = riskFilter.value;
      currentPage = 0;
      loadHistory();
    });
  }

  await loadHistory();
});

async function loadHistory() {
  const tbody = document.getElementById('history-tbody');
  const paginationContainer = document.getElementById('pagination-container');
  if (!tbody) return;

  tbody.innerHTML = `
    <tr>
      <td colspan="7" class="text-center py-4 text-muted">
        <span class="spinner-border spinner-border-sm me-2"></span> Loading clinical history...
      </td>
    </tr>
  `;

  try {
    let endpoint = `/predictions?page=${currentPage}&size=${pageSize}`;
    if (currentSearch) endpoint += `&search=${encodeURIComponent(currentSearch)}`;
    if (currentRiskFilter && currentRiskFilter !== 'ALL') endpoint += `&riskLevel=${encodeURIComponent(currentRiskFilter)}`;

    const pageData = await ApiClient.get(endpoint);
    const predictions = pageData.content || [];
    const totalPages = pageData.totalPages || 0;

    renderHistoryTable(predictions);
    renderPagination(totalPages);

  } catch (err) {
    tbody.innerHTML = `
      <tr>
        <td colspan="7" class="text-center py-4 text-danger">
          <i class="bi bi-exclamation-triangle me-2"></i> Failed to load prediction history: ${err.message}
        </td>
      </tr>
    `;
  }
}

function renderHistoryTable(predictions) {
  const tbody = document.getElementById('history-tbody');
  if (!tbody) return;

  if (predictions.length === 0) {
    tbody.innerHTML = `
      <tr>
        <td colspan="7" class="text-center py-5 text-muted">
          <i class="bi bi-search fs-3 d-block mb-2 text-secondary"></i>
          No clinical records found matching your filters.
        </td>
      </tr>
    `;
    return;
  }

  tbody.innerHTML = predictions.map((p, idx) => {
    const isHighRisk = p.prediction === 1;
    const dateStr = p.createdAt ? new Date(p.createdAt).toLocaleString() : 'N/A';
    const probStr = p.probability !== null ? `${(p.probability * 100).toFixed(1)}%` : 'N/A';

    return `
      <tr>
        <td class="text-muted small">${currentPage * pageSize + idx + 1}</td>
        <td class="fw-bold">${escapeHtml(p.patientName)}</td>
        <td>${p.clinicalInputs?.age || 'N/A'} yrs (${p.clinicalInputs?.sex === 1 ? 'Male' : 'Female'})</td>
        <td>
          <span class="badge ${isHighRisk ? 'badge-risk-high' : 'badge-risk-low'}">
            <i class="bi bi-${isHighRisk ? 'exclamation-circle' : 'check-circle'} me-1"></i>
            ${escapeHtml(p.label)}
          </span>
        </td>
        <td class="fw-bold ${isHighRisk ? 'text-danger' : 'text-success'}">${probStr}</td>
        <td class="text-muted small">${dateStr}</td>
        <td class="text-end text-nowrap">
          <a href="/result.html?id=${p.id}" class="btn btn-sm btn-outline-primary me-1" title="View Details">
            <i class="bi bi-eye"></i>
          </a>
          <button class="btn btn-sm btn-outline-secondary me-1" onclick="ApiClient.downloadPdf('${p.id}')" title="Download PDF">
            <i class="bi bi-file-earmark-pdf"></i>
          </button>
          <button class="btn btn-sm btn-outline-danger" onclick="confirmDelete('${p.id}', '${escapeHtml(p.patientName)}')" title="Delete Record">
            <i class="bi bi-trash"></i>
          </button>
        </td>
      </tr>
    `;
  }).join('');
}

function renderPagination(totalPages) {
  const container = document.getElementById('pagination-container');
  if (!container) return;

  if (totalPages <= 1) {
    container.innerHTML = '';
    return;
  }

  let html = `
    <ul class="pagination pagination-sm justify-content-center mb-0">
      <li class="page-item ${currentPage === 0 ? 'disabled' : ''}">
        <button class="page-link" onclick="changePage(${currentPage - 1})">&laquo; Previous</button>
      </li>
  `;

  for (let i = 0; i < totalPages; i++) {
    html += `
      <li class="page-item ${i === currentPage ? 'active' : ''}">
        <button class="page-link" onclick="changePage(${i})">${i + 1}</button>
      </li>
    `;
  }

  html += `
      <li class="page-item ${currentPage >= totalPages - 1 ? 'disabled' : ''}">
        <button class="page-link" onclick="changePage(${currentPage + 1})">Next &raquo;</button>
      </li>
    </ul>
  `;

  container.innerHTML = html;
}

window.changePage = function(page) {
  currentPage = page;
  loadHistory();
};

window.confirmDelete = async function(id, name) {
  if (!confirm(`Are you sure you want to delete the clinical record for "${name}"? This cannot be undone.`)) {
    return;
  }

  try {
    await ApiClient.delete(`/predictions/${id}`);
    loadHistory();
  } catch (err) {
    alert('Failed to delete prediction: ' + err.message);
  }
};

function escapeHtml(str) {
  if (!str) return '';
  const div = document.createElement('div');
  div.textContent = str;
  return div.innerHTML;
}
