/**
 * Prediction Result Showcase & Model Explainability
 */

document.addEventListener('DOMContentLoaded', async () => {
  const params = new URLSearchParams(window.location.search);
  const predictionId = params.get('id');

  let resultData = null;

  // Try reading from sessionStorage first
  const cached = sessionStorage.getItem('heartrisk_current_result');
  if (cached) {
    try {
      const parsed = JSON.parse(cached);
      if (!predictionId || parsed.id === predictionId) {
        resultData = parsed;
      }
    } catch (e) {
      console.warn('Could not parse cached result:', e);
    }
  }

  // If not in cache and ID is in URL, fetch from API
  if (!resultData && predictionId) {
    try {
      resultData = await ApiClient.get(`/predictions/${predictionId}`);
    } catch (err) {
      showErrorState(err.message || 'Unable to retrieve prediction result.');
      return;
    }
  }

  if (!resultData) {
    showErrorState('No prediction data found. Please run a new prediction first.');
    return;
  }

  renderResultPage(resultData);
});

function renderResultPage(data) {
  const container = document.getElementById('result-container');
  if (!container) return;

  const isHighRisk = data.prediction === 1;
  const isAuth = Auth.isAuthenticated();
  const probabilityPct = data.probability !== null && data.probability !== undefined
    ? (data.probability * 100).toFixed(1)
    : null;

  const dateStr = data.createdAt ? new Date(data.createdAt).toLocaleString() : new Date().toLocaleString();

  const features = Array.isArray(data.featureImportance) ? data.featureImportance : [];

  container.innerHTML = `
    <!-- Top Result Banner -->
    <div class="result-banner ${isHighRisk ? 'high-risk' : 'low-risk'} animate-fade-in">
      <div class="result-icon-large">
        <i class="bi bi-${isHighRisk ? 'exclamation-octagon-fill' : 'shield-fill-check'}"></i>
      </div>
      <div class="badge ${isHighRisk ? 'badge-risk-high' : 'badge-risk-low'} mb-3">
        ${isHighRisk ? 'ELEVATED CARDIOVASCULAR RISK' : 'LOW RISK ASSESSMENT'}
      </div>
      <h1 class="result-headline">${escapeHtml(data.label)}</h1>
      <p class="result-subhead">
        Analysis for patient <strong class="text-white">${escapeHtml(data.patientName)}</strong> based on clinical biomarkers.
      </p>

      <!-- Probability Gauge -->
      ${probabilityPct !== null ? `
      <div class="probability-gauge-container">
        <div class="prob-meter-label" style="color: #cbd5e1;">Estimated ML Disease Probability</div>
        <div class="prob-meter-value">${probabilityPct}%</div>
        <div class="progress progress-risk">
          <div class="progress-bar ${isHighRisk ? 'bg-danger' : 'bg-success'}" 
               role="progressbar" 
               style="width: ${probabilityPct}%;" 
               aria-valuenow="${probabilityPct}" 
               aria-valuemin="0" 
               aria-valuemax="100">
          </div>
        </div>
        <div class="d-flex justify-content-between mt-2" style="font-size: 0.75rem; color: #94a3b8;">
          <span>0% (Low Risk)</span>
          <span>Threshold: 50%</span>
          <span>100% (High Risk)</span>
        </div>
      </div>
      ` : ''}

      ${data.sourceType === 'MEDICAL_REPORT' ? `
      <div class="mb-3 mt-3 px-3 py-2 bg-subtle rounded border border-info border-opacity-25 d-inline-flex align-items-center gap-2">
        <i class="bi bi-file-earmark-medical text-info fs-5"></i>
        <span class="small text-muted">Originated from Medical Report: <strong class="text-white">${escapeHtml(data.sourceFilename || 'Uploaded Document')}</strong></span>
      </div>
      ` : ''}

      <!-- Action Buttons -->
      <div class="d-flex flex-wrap justify-content-center gap-3 mt-4">
        <button id="btn-download-pdf" class="btn btn-primary px-4 py-2">
          <i class="bi bi-file-earmark-pdf-fill me-2"></i> Download PDF Medical Report
        </button>
        <a href="/report-analysis.html" class="btn btn-outline-info px-4 py-2">
          <i class="bi bi-file-earmark-arrow-up me-2"></i> Upload New Report
        </a>
        ${!data.isSaved && isAuth ? `
        <button id="btn-save-prediction" class="btn btn-outline-primary px-4 py-2">
          <i class="bi bi-bookmark-plus me-2"></i> Save to My Account
        </button>
        ` : ''}
        ${!isAuth ? `
        <a href="/login.html" class="btn btn-outline-primary px-4 py-2">
          <i class="bi bi-person-check me-2"></i> Sign in to Save History
        </a>
        ` : ''}
        <a href="/prediction.html" class="btn btn-secondary px-4 py-2">
          <i class="bi bi-plus-circle me-2"></i> Manual Input
        </a>
      </div>
    </div>


    <!-- Metadata & Details Grid -->
    <div class="row g-4 mb-4">
      <!-- Clinical Summary Card -->
      <div class="col-lg-6">
        <div class="card-medical h-100">
          <div class="card-header d-flex justify-content-between align-items-center">
            <span class="text-white"><i class="bi bi-clipboard2-pulse me-2 text-primary"></i> Submitted Patient Biomarkers</span>
            <small class="text-muted">${dateStr}</small>
          </div>
          <div class="card-body">
            <table class="table table-sm table-borderless mb-0">
              <tbody>
                <tr>
                  <td class="text-muted fw-bold">Patient Name:</td>
                  <td class="fw-bold text-white">${escapeHtml(data.patientName)}</td>
                </tr>
                <tr>
                  <td class="text-muted">Age / Sex:</td>
                  <td class="text-white">${data.clinicalInputs?.age || 'N/A'} yrs / ${data.clinicalInputs?.sex === 1 ? 'Male' : 'Female'}</td>
                </tr>
                <tr>
                  <td class="text-muted">Chest Pain Type:</td>
                  <td class="text-white">${getCpText(data.clinicalInputs?.cp)}</td>
                </tr>
                <tr>
                  <td class="text-muted">Resting BP:</td>
                  <td class="text-white">${data.clinicalInputs?.trestbps || 'N/A'} mm Hg</td>
                </tr>
                <tr>
                  <td class="text-muted">Cholesterol:</td>
                  <td class="text-white">${data.clinicalInputs?.chol || 'N/A'} mg/dl</td>
                </tr>
                <tr>
                  <td class="text-muted">Max Heart Rate:</td>
                  <td class="text-white">${data.clinicalInputs?.thalach || 'N/A'} bpm</td>
                </tr>
                <tr>
                  <td class="text-muted">Exercise Angina:</td>
                  <td class="text-white">${data.clinicalInputs?.exang === 1 ? 'Yes' : 'No'}</td>
                </tr>
                <tr>
                  <td class="text-muted">ST Depression (oldpeak):</td>
                  <td class="text-white">${data.clinicalInputs?.oldpeak || '0.0'} mm</td>
                </tr>
                <tr>
                  <td class="text-muted">Thallium Defect:</td>
                  <td class="text-white">${getThalText(data.clinicalInputs?.thal)}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </div>

      <!-- Model Explainability & Feature Importance Card -->
      <div class="col-lg-6">
        <div class="card-medical h-100">
          <div class="card-header text-white">
            <i class="bi bi-cpu me-2 text-primary"></i> Model Architecture &amp; Explainability
          </div>
          <div class="card-body">
            <div class="d-flex justify-content-between mb-3 pb-2 border-bottom">
              <div>
                <div class="text-muted small">Trained Model</div>
                <div class="fw-bold text-white">${escapeHtml(data.modelName || 'Gradient Boosting')} (v${escapeHtml(data.modelVersion || '1.0')})</div>
              </div>
              <div class="text-end">
                <div class="text-muted small">5-Fold CV Accuracy</div>
                <div class="fw-bold text-primary">80.11% (Tuned GBT)</div>
              </div>
            </div>

            <div class="mb-2">
              <span class="fw-bold small text-white">Global Model-Level Feature Importance (Not Patient-Specific):</span>
              <p class="text-muted small mb-3">
                <em>These weights reflect overall feature importance across the trained Gradient Boosting ensemble, not an individual patient explanation.</em>
              </p>
            </div>

            <div id="feature-importance-list">
              ${features.length > 0 ? features.map(f => {
                const pct = (f.importance * 100).toFixed(1);
                return `
                  <div class="importance-bar-wrapper">
                    <div class="importance-bar-label">
                      <span>${escapeHtml(f.displayName || f.feature)}</span>
                      <span class="text-primary fw-bold">${pct}%</span>
                    </div>
                    <div class="progress importance-progress">
                      <div class="progress-bar bg-primary" role="progressbar" style="width: ${pct}%"></div>
                    </div>
                  </div>
                `;
              }).join('') : '<p class="text-muted small mb-0">Feature importance metadata was not recorded for this historical prediction.</p>'}
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Medical Disclaimer -->
    <div class="medical-disclaimer-banner">
      <i class="bi bi-shield-exclamation disclaimer-icon"></i>
      <div>
        <strong>Clinical Decision-Support Notice & Medical Disclaimer:</strong>
        <p class="mb-0 mt-1">
          This software provides an ML-based heart disease risk prediction for educational and decision-support purposes.
          It is not an independent medical diagnosis and should never replace clinical judgment, diagnostic laboratory tests, or professional medical consultation.
        </p>
      </div>
    </div>
  `;

  // Attach event listeners
  const btnDownloadPdf = document.getElementById('btn-download-pdf');
  if (btnDownloadPdf && data.id) {
    btnDownloadPdf.addEventListener('click', async () => {
      btnDownloadPdf.disabled = true;
      btnDownloadPdf.innerHTML = `<span class="spinner-border spinner-border-sm me-2"></span>Generating PDF...`;
      try {
        await ApiClient.downloadPdf(data.id);
      } catch (err) {
        alert('Could not download PDF report: ' + err.message);
      } finally {
        btnDownloadPdf.disabled = false;
        btnDownloadPdf.innerHTML = `<i class="bi bi-file-earmark-pdf-fill me-2"></i> Download PDF Medical Report`;
      }
    });
  }

  const btnSave = document.getElementById('btn-save-prediction');
  if (btnSave && data.id) {
    btnSave.addEventListener('click', async () => {
      btnSave.disabled = true;
      try {
        await ApiClient.post(`/predictions/${data.id}/save`, {});
        btnSave.classList.remove('btn-outline-primary');
        btnSave.classList.add('btn-success');
        btnSave.innerHTML = `<i class="bi bi-check2-circle me-1"></i> Saved to Account`;
      } catch (err) {
        alert('Could not save prediction: ' + err.message);
        btnSave.disabled = false;
      }
    });
  }
}

function showErrorState(message) {
  const container = document.getElementById('result-container');
  if (!container) return;
  container.innerHTML = `
    <div class="card-medical text-center p-5 my-5">
      <div class="text-danger mb-3" style="font-size: 3rem;">
        <i class="bi bi-exclamation-triangle"></i>
      </div>
      <h3 class="fw-bold mb-2">Prediction Not Found</h3>
      <p class="text-muted mb-4">${escapeHtml(message)}</p>
      <div>
        <a href="/prediction.html" class="btn btn-primary px-4 py-2">
          <i class="bi bi-arrow-left me-2"></i> Go to Prediction Form
        </a>
      </div>
    </div>
  `;
}

function getCpText(cp) {
  const map = { 1: '1: Typical Angina', 2: '2: Atypical Angina', 3: '3: Non-Anginal Pain', 4: '4: Asymptomatic' };
  return map[cp] || cp || 'N/A';
}

function getThalText(thal) {
  const map = { '3': '3: Normal', '6': '6: Fixed Defect', '7': '7: Reversible Defect', '?': 'Unknown' };
  return map[thal] || thal || 'N/A';
}

function escapeHtml(str) {
  if (!str) return '';
  const div = document.createElement('div');
  div.textContent = str;
  return div.innerHTML;
}
