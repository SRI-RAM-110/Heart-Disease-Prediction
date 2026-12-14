/**
 * Prediction Form Logic with Review Step & Validation
 */

document.addEventListener('DOMContentLoaded', () => {
  const form = document.getElementById('prediction-form');
  const reviewModalEl = document.getElementById('reviewModal');
  const reviewModal = reviewModalEl ? new bootstrap.Modal(reviewModalEl) : null;
  const btnReview = document.getElementById('btn-review');
  const btnConfirmPredict = document.getElementById('btn-confirm-predict');
  const btnLoadHighRisk = document.getElementById('btn-load-high-risk');
  const btnLoadLowRisk = document.getElementById('btn-load-low-risk');
  const alertContainer = document.getElementById('alert-container');

  // Load High-Risk Sample
  if (btnLoadHighRisk) {
    btnLoadHighRisk.addEventListener('click', () => {
      populateForm({
        patientName: 'Robert Vance',
        age: 67,
        sex: '1',
        cp: '4',         // Asymptomatic
        trestbps: 160,
        chol: 286,
        fbs: '0',
        restecg: '2',    // Hypertrophy
        thalach: 108,
        exang: '1',      // Yes
        oldpeak: 2.5,
        slope: '2',      // Flat
        ca: '2',         // 2 vessels
        thal: '7'        // Reversible defect
      });
      showAlert('Loaded verified high-risk clinical profile from Cleveland dataset.', 'info');
    });
  }

  // Load Low-Risk Sample
  if (btnLoadLowRisk) {
    btnLoadLowRisk.addEventListener('click', () => {
      populateForm({
        patientName: 'Sarah Jenkins',
        age: 37,
        sex: '0',
        cp: '2',         // Atypical angina
        trestbps: 115,
        chol: 195,
        fbs: '0',
        restecg: '0',    // Normal
        thalach: 175,
        exang: '0',      // No
        oldpeak: 0.2,
        slope: '1',      // Upsloping
        ca: '0',         // 0 vessels
        thal: '3'        // Normal
      });
      showAlert('Loaded verified low-risk clinical profile from Cleveland dataset.', 'info');
    });
  }

  function populateForm(data) {
    for (const [key, value] of Object.entries(data)) {
      const field = document.getElementById(key);
      if (field) {
        field.value = value;
        field.classList.remove('is-invalid');
      }
    }
  }

  function getFormData() {
    return {
      patientName: document.getElementById('patientName').value.trim(),
      age: parseFloat(document.getElementById('age').value),
      sex: parseInt(document.getElementById('sex').value, 10),
      cp: parseInt(document.getElementById('cp').value, 10),
      trestbps: parseFloat(document.getElementById('trestbps').value),
      chol: parseFloat(document.getElementById('chol').value),
      fbs: parseInt(document.getElementById('fbs').value, 10),
      restecg: parseInt(document.getElementById('restecg').value, 10),
      thalach: parseFloat(document.getElementById('thalach').value),
      exang: parseInt(document.getElementById('exang').value, 10),
      oldpeak: parseFloat(document.getElementById('oldpeak').value),
      slope: parseInt(document.getElementById('slope').value, 10),
      ca: document.getElementById('ca').value,
      thal: document.getElementById('thal').value,
      saveToHistory: document.getElementById('saveToHistory') ? document.getElementById('saveToHistory').checked : true
    };
  }

  function validateForm() {
    let isValid = true;
    const requiredInputs = form.querySelectorAll('input, select');

    requiredInputs.forEach(input => {
      if (input.id === 'saveToHistory') return;
      if (!input.checkValidity() || input.value === '') {
        input.classList.add('is-invalid');
        isValid = false;
      } else {
        input.classList.remove('is-invalid');
      }
    });

    return isValid;
  }

  // Review Step button clicked
  if (btnReview) {
    btnReview.addEventListener('click', (e) => {
      e.preventDefault();
      clearAlert();

      if (!validateForm()) {
        showAlert('Please fill in all clinical parameters with valid values.', 'danger');
        return;
      }

      const data = getFormData();
      populateReviewModal(data);
      if (reviewModal) {
        reviewModal.show();
      }
    });
  }

  function populateReviewModal(data) {
    const container = document.getElementById('review-content-list');
    if (!container) return;

    const cpLabels = { 1: '1: Typical Angina', 2: '2: Atypical Angina', 3: '3: Non-Anginal Pain', 4: '4: Asymptomatic (High Risk)' };
    const restecgLabels = { 0: '0: Normal', 1: '1: ST-T Abnormality', 2: '2: LV Hypertrophy' };
    const slopeLabels = { 1: '1: Upsloping', 2: '2: Flat', 3: '3: Downsloping' };
    const thalLabels = { '3': '3: Normal', '6': '6: Fixed Defect', '7': '7: Reversible Defect', '?': 'Unknown' };

    container.innerHTML = `
      <div class="row g-3">
        <div class="col-12">
          <div class="p-3 rounded-3 card-subtle-box" style="background-color: #162032 !important; border: 1px solid #2d3b55 !important;">
            <h6 class="text-primary fw-bold mb-2">Patient Demographics</h6>
            <div class="review-param-item">
              <span class="review-param-label">Patient Name:</span>
              <span class="review-param-value">${escapeHtml(data.patientName)}</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Age & Biological Sex:</span>
              <span class="review-param-value">${data.age} yrs (${data.sex === 1 ? 'Male' : 'Female'})</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Chest Pain Type:</span>
              <span class="review-param-value">${cpLabels[data.cp] || data.cp}</span>
            </div>
          </div>
        </div>
        <div class="col-12">
          <div class="p-3 rounded-3 card-subtle-box" style="background-color: #162032 !important; border: 1px solid #2d3b55 !important;">
            <h6 class="text-primary fw-bold mb-2">Clinical Biomarkers</h6>
            <div class="review-param-item">
              <span class="review-param-label">Resting Blood Pressure:</span>
              <span class="review-param-value">${data.trestbps} mm Hg</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Serum Cholesterol:</span>
              <span class="review-param-value">${data.chol} mg/dl</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Fasting Blood Sugar > 120:</span>
              <span class="review-param-value">${data.fbs === 1 ? 'Yes (>120)' : 'No (Normal)'}</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Resting ECG:</span>
              <span class="review-param-value">${restecgLabels[data.restecg] || data.restecg}</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Max Heart Rate Achieved:</span>
              <span class="review-param-value">${data.thalach} bpm</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Exercise-Induced Angina:</span>
              <span class="review-param-value">${data.exang === 1 ? 'Yes' : 'No'}</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">ST Depression (oldpeak):</span>
              <span class="review-param-value">${data.oldpeak} mm</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">ST Segment Slope:</span>
              <span class="review-param-value">${slopeLabels[data.slope] || data.slope}</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Fluoroscopy Vessels (ca):</span>
              <span class="review-param-value">${data.ca}</span>
            </div>
            <div class="review-param-item">
              <span class="review-param-label">Thallium Defect:</span>
              <span class="review-param-value">${thalLabels[data.thal] || data.thal}</span>
            </div>
          </div>
        </div>
      </div>
    `;
  }

  // Confirm & Predict button clicked
  if (btnConfirmPredict) {
    btnConfirmPredict.addEventListener('click', async () => {
      const data = getFormData();
      btnConfirmPredict.disabled = true;
      btnConfirmPredict.innerHTML = `<span class="spinner-border spinner-border-sm me-2" role="status"></span>Analyzing Biomarkers...`;

      try {
        const result = await ApiClient.post('/predictions', data);

        if (result.guestAccessToken) {
          ApiClient.setGuestToken(result.id, result.guestAccessToken);
        }

        // Cache result in sessionStorage
        sessionStorage.setItem('heartrisk_current_result', JSON.stringify(result));
        
        if (reviewModal) {
          reviewModal.hide();
        }

        // Navigate to result page
        window.location.href = `/result.html?id=${result.id}`;

      } catch (err) {
        if (reviewModal) {
          reviewModal.hide();
        }
        btnConfirmPredict.disabled = false;
        btnConfirmPredict.innerHTML = `Confirm & Generate Prediction`;

        const detailsMsg = err.details ? `<br><small>${err.details.join('<br>')}</small>` : '';
        showAlert(`Prediction failed: ${err.message}${detailsMsg}`, 'danger');
      }
    });
  }

  function showAlert(message, type) {
    if (!alertContainer) return;
    alertContainer.innerHTML = `
      <div class="alert alert-${type} alert-dismissible fade show shadow-sm" role="alert">
        <i class="bi bi-${type === 'danger' ? 'exclamation-triangle-fill' : 'info-circle-fill'} me-2"></i>
        ${message}
        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
      </div>
    `;
  }

  function clearAlert() {
    if (alertContainer) alertContainer.innerHTML = '';
  }

  function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
  }
});
