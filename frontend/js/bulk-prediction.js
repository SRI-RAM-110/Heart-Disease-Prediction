/**
 * Bulk CSV & Excel Prediction Client Logic
 */
(function () {
  const MAX_FILE_SIZE_BYTES = 12 * 1024 * 1024;
  const ALLOWED_EXTENSIONS = ['.csv', '.xlsx', '.xls'];

  let selectedFile = null;
  let bulkResponse = null;

  const dropzone = document.getElementById('bulk-dropzone');
  const fileInput = document.getElementById('bulk-file-input');
  const btnBrowse = document.getElementById('btn-browse-bulk');
  const filePreview = document.getElementById('bulk-file-preview');
  const previewName = document.getElementById('bulk-preview-name');
  const previewSize = document.getElementById('bulk-preview-size');
  const btnReset = document.getElementById('btn-reset-bulk');
  const btnRun = document.getElementById('btn-run-bulk');
  const btnDownloadTemplate = document.getElementById('btn-download-template');

  const uploadSection = document.getElementById('bulk-upload-section');
  const processingSection = document.getElementById('bulk-processing-section');
  const resultsSection = document.getElementById('bulk-results-section');
  const alertContainer = document.getElementById('bulk-alert-container');

  const statTotal = document.getElementById('stat-total-rows');
  const statHigh = document.getElementById('stat-high-risk');
  const statLow = document.getElementById('stat-low-risk');
  const statErrors = document.getElementById('stat-error-rows');
  const resultSubtitle = document.getElementById('bulk-result-subtitle');
  const tbody = document.getElementById('bulk-results-tbody');

  const searchInput = document.getElementById('bulk-search-input');
  const filterSelect = document.getElementById('bulk-filter-select');
  const btnExportCsv = document.getElementById('btn-export-csv');
  const btnExportXlsx = document.getElementById('btn-export-xlsx');
  const btnPrint = document.getElementById('btn-print-report');
  const btnNewBulk = document.getElementById('btn-new-bulk');

  document.addEventListener('DOMContentLoaded', () => {
    if (typeof Auth !== 'undefined' && Auth.renderNavbar) {
      Auth.renderNavbar();
    }
    initEvents();
  });

  function initEvents() {
    if (btnBrowse) btnBrowse.addEventListener('click', () => fileInput.click());

    ['dragenter', 'dragover', 'dragleave', 'drop'].forEach((ev) => {
      dropzone.addEventListener(ev, (e) => {
        e.preventDefault();
        e.stopPropagation();
      });
    });
    ['dragenter', 'dragover'].forEach((ev) => {
      dropzone.addEventListener(ev, () => dropzone.classList.add('dragover'));
    });
    ['dragleave', 'drop'].forEach((ev) => {
      dropzone.addEventListener(ev, () => dropzone.classList.remove('dragover'));
    });
    dropzone.addEventListener('drop', (e) => {
      if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
        handleFileSelected(e.dataTransfer.files[0]);
      }
    });
    fileInput.addEventListener('change', () => {
      if (fileInput.files && fileInput.files.length > 0) {
        handleFileSelected(fileInput.files[0]);
      }
    });

    btnReset.addEventListener('click', resetAll);
    btnNewBulk.addEventListener('click', resetAll);
    btnRun.addEventListener('click', runBulkPrediction);
    btnDownloadTemplate.addEventListener('click', downloadSampleCsv);
    searchInput.addEventListener('input', renderTable);
    filterSelect.addEventListener('change', renderTable);
    btnExportCsv.addEventListener('click', exportCsvReport);
    btnExportXlsx.addEventListener('click', exportExcelReport);
    btnPrint.addEventListener('click', () => window.print());
  }

  function handleFileSelected(file) {
    clearAlert();
    const ext = '.' + file.name.split('.').pop().toLowerCase();
    if (!ALLOWED_EXTENSIONS.includes(ext)) {
      showAlert(`Unsupported format (${ext}). Please upload .csv, .xlsx, or .xls.`, 'danger');
      return;
    }
    if (file.size === 0) {
      showAlert('Uploaded file is empty (0 bytes).', 'danger');
      return;
    }
    if (file.size > MAX_FILE_SIZE_BYTES) {
      showAlert('File exceeds the 12 MB maximum limit.', 'danger');
      return;
    }
    selectedFile = file;
    previewName.textContent = file.name;
    previewSize.textContent = `${(file.size / 1024).toFixed(1)} KB`;
    filePreview.classList.remove('d-none');
    dropzone.classList.add('d-none');
  }

  function resetAll() {
    selectedFile = null;
    bulkResponse = null;
    fileInput.value = '';
    filePreview.classList.add('d-none');
    dropzone.classList.remove('d-none');
    uploadSection.classList.remove('d-none');
    processingSection.classList.add('d-none');
    resultsSection.classList.add('d-none');
    searchInput.value = '';
    filterSelect.value = 'ALL';
    clearAlert();
  }

  async function runBulkPrediction() {
    if (!selectedFile) {
      showAlert('Please select a CSV or Excel file first.', 'warning');
      return;
    }
    clearAlert();
    uploadSection.classList.add('d-none');
    processingSection.classList.remove('d-none');

    const formData = new FormData();
    formData.append('file', selectedFile);

    const headers = {};
    const token = typeof ApiClient !== 'undefined' ? ApiClient.getAuthToken() : localStorage.getItem('heartrisk_token');
    if (token) headers['Authorization'] = 'Bearer ' + token;

    try {
      const response = await fetch('/api/predictions/bulk', {
        method: 'POST',
        headers,
        body: formData
      });
      const data = await response.json();
      if (!response.ok) {
        throw new Error(data.message || data.error || 'Bulk prediction failed.');
      }

      bulkResponse = data;
      processingSection.classList.add('d-none');
      resultsSection.classList.remove('d-none');

      statTotal.textContent = data.totalRows ?? 0;
      statHigh.textContent = data.highRiskCount ?? 0;
      statLow.textContent = data.lowRiskCount ?? 0;
      statErrors.textContent = data.errorCount ?? 0;
      resultSubtitle.textContent = `File: ${data.filename} • Model: ${data.modelName || 'Gradient Boosting'} v${data.modelVersion || '1.0'}`;

      renderTable();
      showAlert(`Processed ${data.totalRows} row(s): ${data.highRiskCount} High Risk, ${data.lowRiskCount} Low Risk, ${data.errorCount} Validation Error(s).`, 'success');
    } catch (err) {
      processingSection.classList.add('d-none');
      uploadSection.classList.remove('d-none');
      showAlert(`Bulk Processing Error: ${err.message}`, 'danger');
    }
  }

  function renderTable() {
    if (!bulkResponse || !Array.isArray(bulkResponse.results)) return;
    const q = searchInput.value.trim().toLowerCase();
    const filter = filterSelect.value;

    const rows = bulkResponse.results.filter((r) => {
      if (filter === 'HIGH' && r.prediction !== 1) return false;
      if (filter === 'LOW' && r.prediction !== 0) return false;
      if (filter === 'ERROR' && r.status !== 'ERROR') return false;
      if (q) {
        const hay = `${r.rowNumber} ${r.patientName || ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    if (rows.length === 0) {
      tbody.innerHTML = '<tr><td colspan="7" class="text-center text-muted py-4">No matching records found.</td></tr>';
      return;
    }

    tbody.innerHTML = rows.map((r) => {
      const inp = r.inputs || {};
      const sexLabel = inp.sex === 1 ? 'M' : (inp.sex === 0 ? 'F' : '-');
      const probPct = r.probability != null ? `${(r.probability * 100).toFixed(1)}%` : '-';
      const badge = r.status === 'ERROR'
        ? '<span class="badge bg-warning-subtle text-warning">Validation Error</span>'
        : (r.prediction === 1
          ? '<span class="badge bg-danger-subtle text-danger">High Risk</span>'
          : '<span class="badge bg-success-subtle text-success">Low Risk</span>');
      const notes = r.status === 'ERROR'
        ? `<span class="text-warning small">${escapeHtml((r.errors || []).join('; '))}</span>`
        : `<span class="text-muted small">${escapeHtml(r.label || '')}</span>`;

      return `
        <tr>
          <td class="text-muted">${r.rowNumber}</td>
          <td class="fw-semibold text-white">${escapeHtml(r.patientName || '')}</td>
          <td>${inp.age ?? '-'} / ${sexLabel}</td>
          <td class="small text-muted">${inp.trestbps ?? '-'} / ${inp.chol ?? '-'} / ${inp.thalach ?? '-'}</td>
          <td class="fw-bold">${probPct}</td>
          <td>${badge}</td>
          <td>${notes}</td>
        </tr>
      `;
    }).join('');
  }

  function buildExportRows() {
    return (bulkResponse?.results || []).map((r) => {
      const inp = r.inputs || {};
      return {
        Row: r.rowNumber,
        PatientName: r.patientName,
        Status: r.status,
        Prediction: r.prediction != null ? r.prediction : '',
        RiskLevel: r.riskLevel || '',
        ProbabilityPercent: r.probability != null ? (r.probability * 100).toFixed(2) : '',
        Label: r.label || '',
        Errors: (r.errors || []).join('; '),
        age: inp.age ?? '',
        sex: inp.sex ?? '',
        cp: inp.cp ?? '',
        trestbps: inp.trestbps ?? '',
        chol: inp.chol ?? '',
        fbs: inp.fbs ?? '',
        restecg: inp.restecg ?? '',
        thalach: inp.thalach ?? '',
        exang: inp.exang ?? '',
        oldpeak: inp.oldpeak ?? '',
        slope: inp.slope ?? '',
        ca: inp.ca ?? '',
        thal: inp.thal ?? ''
      };
    });
  }

  function exportCsvReport() {
    const rows = buildExportRows();
    if (rows.length === 0) return;
    const headers = Object.keys(rows[0]);
    const escapeCsv = (v) => `"${String(v ?? '').replace(/"/g, '""')}"`;
    const lines = [headers.join(',')].concat(
      rows.map((row) => headers.map((h) => escapeCsv(row[h])).join(','))
    );
    const blob = new Blob([lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' });
    triggerDownload(blob, `HeartDisease_Bulk_Report_${Date.now()}.csv`);
  }

  function exportExcelReport() {
    const rows = buildExportRows();
    if (rows.length === 0) return;
    if (typeof XLSX === 'undefined') {
      showAlert('Excel library could not load offline; exporting CSV instead.', 'warning');
      exportCsvReport();
      return;
    }
    const wb = XLSX.utils.book_new();
    const summaryData = [
      { Metric: 'Source File', Value: bulkResponse.filename },
      { Metric: 'Model', Value: `${bulkResponse.modelName} v${bulkResponse.modelVersion}` },
      { Metric: 'Total Rows', Value: bulkResponse.totalRows },
      { Metric: 'Successful Predictions', Value: bulkResponse.successCount },
      { Metric: 'High Risk Count', Value: bulkResponse.highRiskCount },
      { Metric: 'Low Risk Count', Value: bulkResponse.lowRiskCount },
      { Metric: 'Validation Errors', Value: bulkResponse.errorCount }
    ];
    XLSX.utils.book_append_sheet(wb, XLSX.utils.json_to_sheet(summaryData), 'Summary');
    XLSX.utils.book_append_sheet(wb, XLSX.utils.json_to_sheet(rows), 'Predictions');
    XLSX.writeFile(wb, `HeartDisease_Bulk_Report_${Date.now()}.xlsx`);
  }

  function downloadSampleCsv() {
    const sample = [
      'patientName,age,sex,cp,trestbps,chol,fbs,restecg,thalach,exang,oldpeak,slope,ca,thal',
      'David Miller,63,1,1,140,254,1,0,128,1,2.1,2,2,7',
      'Sarah Jenkins,37,0,2,115,180,0,0,175,0,0.0,1,0,3',
      'Robert Chen,67,1,4,160,286,0,2,108,1,2.5,2,2,7',
      'Elena Gomez,48,0,1,120,210,0,1,165,0,0.4,1,0,3',
      'Michael Scott,59,1,2,150,275,1,0,135,1,1.8,2,2,7'
    ].join('\r\n');
    const blob = new Blob([sample], { type: 'text/csv;charset=utf-8;' });
    triggerDownload(blob, 'heart_disease_bulk_template.csv');
  }

  function triggerDownload(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  }

  function showAlert(msg, type = 'info') {
    if (!alertContainer) return;
    alertContainer.innerHTML = `
      <div class="alert alert-${type} alert-dismissible fade show" role="alert">
        <div>${escapeHtml(msg)}</div>
        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
      </div>
    `;
  }

  function clearAlert() {
    if (alertContainer) alertContainer.innerHTML = '';
  }

  function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }
})();
