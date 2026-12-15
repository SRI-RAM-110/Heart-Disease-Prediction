/**
 * Heart Disease Prediction - Medical Report Intelligence Client Controller
 * Handles document upload, OCR/NLP extraction, clinical parameter review,
 * validation, and AI risk prediction submission.
 */

(function () {
  'use strict';

  // Config & Limits
  const MAX_FILE_SIZE_BYTES = 12 * 1024 * 1024; // 12 MB
  const ALLOWED_EXTENSIONS = ['.pdf', '.docx', '.doc', '.jpg', '.jpeg', '.png'];

  // DOM Elements
  const dropzone = document.getElementById('report-dropzone');
  const fileInput = document.getElementById('report-file-input');
  const btnBrowse = document.getElementById('btn-browse-file');
  const alertContainer = document.getElementById('alert-container');

  const uploadSection = document.getElementById('upload-section');
  const processingSection = document.getElementById('processing-section');
  const reviewSection = document.getElementById('review-section');

  const filePreviewGroup = document.getElementById('file-preview-group');
  const previewFilename = document.getElementById('preview-filename');
  const previewFilesize = document.getElementById('preview-filesize');
  const btnDiscardFile = document.getElementById('btn-discard-file');
  const btnStartExtraction = document.getElementById('btn-start-extraction');

  const stepUpload = document.getElementById('step-node-upload');
  const stepReview = document.getElementById('step-node-review');
  const stepPredict = document.getElementById('step-node-predict');

  const statFieldsCount = document.getElementById('stat-fields-count');
  const statCompletion = document.getElementById('stat-completion-rate');
  const statQualityBadge = document.getElementById('stat-quality-badge');
  const extractionWarningsBox = document.getElementById('extraction-warnings-box');
  const warningsList = document.getElementById('warnings-list');

  const reviewForm = document.getElementById('extraction-review-form');
  const btnRunPrediction = document.getElementById('btn-run-prediction');
  const btnCancelReview = document.getElementById('btn-cancel-review');

  const btnSamplePdf = document.getElementById('btn-sample-pdf');
  const btnSampleDocx = document.getElementById('btn-sample-docx');

  // State
  let currentFile = null;
  let extractionResult = null;

  // Initialize
  document.addEventListener('DOMContentLoaded', () => {
    initDropzoneEvents();
    initActionButtons();
    initFieldChangeListeners();
  });

  // --- Dropzone & File Selection ---

  function initDropzoneEvents() {
    if (!dropzone || !fileInput) return;

    btnBrowse.addEventListener('click', (e) => {
      e.stopPropagation();
      fileInput.click();
    });

    dropzone.addEventListener('click', () => {
      fileInput.click();
    });

    dropzone.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        fileInput.click();
      }
    });

    ['dragenter', 'dragover'].forEach(eventName => {
      dropzone.addEventListener(eventName, (e) => {
        e.preventDefault();
        e.stopPropagation();
        dropzone.classList.add('dragover');
      }, false);
    });

    ['dragleave', 'drop'].forEach(eventName => {
      dropzone.addEventListener(eventName, (e) => {
        e.preventDefault();
        e.stopPropagation();
        dropzone.classList.remove('dragover');
      }, false);
    });

    dropzone.addEventListener('drop', (e) => {
      const dt = e.dataTransfer;
      const files = dt.files;
      if (files && files.length > 0) {
        handleFileSelected(files[0]);
      }
    });

    fileInput.addEventListener('change', () => {
      if (fileInput.files && fileInput.files.length > 0) {
        handleFileSelected(fileInput.files[0]);
      }
    });
  }

  function handleFileSelected(file) {
    clearAlert();
    const ext = '.' + file.name.split('.').pop().toLowerCase();
    
    if (!ALLOWED_EXTENSIONS.includes(ext)) {
      showAlert(
        `Unsupported format (${ext}). Supported formats: PDF, DOCX, DOC, JPG, JPEG, PNG.`,
        'danger'
      );
      return;
    }

    if (file.size > MAX_FILE_SIZE_BYTES) {
      const sizeMb = (file.size / (1024 * 1024)).toFixed(1);
      showAlert(
        `File is too large (${sizeMb} MB). Maximum allowable upload size is 12 MB.`,
        'danger'
      );
      return;
    }

    currentFile = file;
    previewFilename.textContent = file.name;
    previewFilesize.textContent = formatBytes(file.size);

    filePreviewGroup.classList.remove('d-none');
    dropzone.classList.add('d-none');
  }

  function formatBytes(bytes) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
  }

  function resetUpload() {
    currentFile = null;
    extractionResult = null;
    fileInput.value = '';
    filePreviewGroup.classList.add('d-none');
    dropzone.classList.remove('d-none');
    uploadSection.classList.remove('d-none');
    processingSection.classList.add('d-none');
    reviewSection.classList.add('d-none');

    stepUpload.classList.add('active');
    stepUpload.classList.remove('completed');
    stepReview.classList.remove('active', 'completed');
    stepPredict.classList.remove('active', 'completed');
    clearAlert();
  }

  // --- API & Extraction Workflow ---

  function initActionButtons() {
    if (btnDiscardFile) {
      btnDiscardFile.addEventListener('click', resetUpload);
    }

    if (btnCancelReview) {
      btnCancelReview.addEventListener('click', resetUpload);
    }

    if (btnStartExtraction) {
      btnStartExtraction.addEventListener('click', executeExtraction);
    }

    if (btnRunPrediction) {
      btnRunPrediction.addEventListener('click', executePrediction);
    }

    // Sample Report Generator for quick testing
    if (btnSamplePdf) {
      btnSamplePdf.addEventListener('click', loadSyntheticSampleReport);
    }
  }

  async function executeExtraction() {
    if (!currentFile) {
      showAlert('Please select a medical document to analyze.', 'warning');
      return;
    }

    clearAlert();
    uploadSection.classList.add('d-none');
    processingSection.classList.remove('d-none');

    const formData = new FormData();
    formData.append('file', currentFile);

    try {
      const response = await fetch('/api/predictions/upload-report', {
        method: 'POST',
        headers: getAuthHeaders(),
        body: formData
      });

      const data = await response.json();

      if (!response.ok) {
        const errorMsg = data.message || data.error || 'Failed to extract clinical data from document.';
        throw new Error(errorMsg);
      }

      extractionResult = data;
      renderReviewStep(data);

    } catch (err) {
      console.error('Document extraction failed:', err);
      processingSection.classList.add('d-none');
      uploadSection.classList.remove('d-none');
      showAlert(`Extraction Error: ${err.message}`, 'danger');
    }
  }

  function renderReviewStep(data) {
    processingSection.classList.add('d-none');
    reviewSection.classList.remove('d-none');

    stepUpload.classList.remove('active');
    stepUpload.classList.add('completed');
    stepReview.classList.add('active');

    const vals = data.extractedValues || {};
    const meta = data.fieldMetadata || {};
    const missing = data.missingFields || [];
    const warnings = data.warnings || [];

    // Summary Stats
    const totalFields = 13;
    const extractedCount = totalFields - missing.length;
    statFieldsCount.textContent = `${extractedCount} / ${totalFields}`;
    const rate = Math.round((extractedCount / totalFields) * 100);
    statCompletion.textContent = `${rate}%`;

    if (rate >= 80) {
      statQualityBadge.className = 'badge bg-success-subtle text-success fw-bold';
      statQualityBadge.textContent = 'High Extraction Fidelity';
    } else if (rate >= 50) {
      statQualityBadge.className = 'badge bg-warning-subtle text-warning fw-bold';
      statQualityBadge.textContent = 'Partial Extraction - Review Required';
    } else {
      statQualityBadge.className = 'badge bg-danger-subtle text-danger fw-bold';
      statQualityBadge.textContent = 'Low Extraction - Complete Missing Fields';
    }

    // Warnings Box
    if (warnings.length > 0) {
      warningsList.innerHTML = warnings.map(w => `
        <li class="warning-item">
          <i class="bi bi-exclamation-triangle-fill flex-shrink-0 text-warning"></i>
          <span>${escapeHtml(w)}</span>
        </li>
      `).join('');
      extractionWarningsBox.classList.remove('d-none');
    } else {
      extractionWarningsBox.classList.add('d-none');
    }

    // Populate Fields and status badges
    setFieldValue('patientName', vals.patientName || '', meta.patientName);
    setFieldValue('age', vals.age != null ? vals.age : '', meta.age);
    setFieldValue('sex', vals.sex != null ? vals.sex : '', meta.sex);
    setFieldValue('cp', vals.cp != null ? vals.cp : '', meta.cp);
    setFieldValue('trestbps', vals.trestbps != null ? vals.trestbps : '', meta.trestbps);
    setFieldValue('chol', vals.chol != null ? vals.chol : '', meta.chol);
    setFieldValue('fbs', vals.fbs != null ? vals.fbs : '', meta.fbs);
    setFieldValue('restecg', vals.restecg != null ? vals.restecg : '', meta.restecg);
    setFieldValue('thalach', vals.thalach != null ? vals.thalach : '', meta.thalach);
    setFieldValue('exang', vals.exang != null ? vals.exang : '', meta.exang);
    setFieldValue('oldpeak', vals.oldpeak != null ? vals.oldpeak : '', meta.oldpeak);
    setFieldValue('slope', vals.slope != null ? vals.slope : '', meta.slope);
    setFieldValue('ca', vals.ca != null ? vals.ca : '', meta.ca);
    setFieldValue('thal', vals.thal != null ? vals.thal : '', meta.thal);

    updateDynamicCompletion();
  }

  function setFieldValue(fieldId, value, metadata) {
    const el = document.getElementById('field-' + fieldId);
    const badgeEl = document.getElementById('badge-' + fieldId);
    const noteEl = document.getElementById('note-' + fieldId);

    if (el) {
      el.value = value;
    }

    if (badgeEl) {
      if (!metadata || metadata.status === 'missing' || value === '') {
        badgeEl.className = 'badge-missing';
        badgeEl.textContent = 'Missing - Input Required';
      } else if (metadata.status === 'requires_review') {
        badgeEl.className = 'badge-review';
        badgeEl.textContent = 'Review / Converted';
      } else {
        badgeEl.className = 'badge-extracted';
        badgeEl.textContent = 'Extracted';
      }
    }

    if (noteEl && metadata && metadata.conversionNote) {
      noteEl.textContent = metadata.conversionNote;
      noteEl.classList.remove('d-none');
    } else if (noteEl) {
      noteEl.classList.add('d-none');
    }
  }

  function initFieldChangeListeners() {
    const requiredInputs = [
      'age', 'sex', 'cp', 'trestbps', 'chol', 'fbs',
      'restecg', 'thalach', 'exang', 'oldpeak', 'slope', 'ca', 'thal'
    ];

    requiredInputs.forEach(id => {
      const el = document.getElementById('field-' + id);
      if (el) {
        el.addEventListener('input', () => {
          const badgeEl = document.getElementById('badge-' + id);
          if (el.value.trim() !== '') {
            if (badgeEl && badgeEl.classList.contains('badge-missing')) {
              badgeEl.className = 'badge-extracted';
              badgeEl.textContent = 'Manually Entered';
            }
            el.classList.remove('is-invalid');
          }
          updateDynamicCompletion();
        });
        el.addEventListener('change', () => {
          updateDynamicCompletion();
        });
      }
    });
  }

  function updateDynamicCompletion() {
    const requiredInputs = [
      'age', 'sex', 'cp', 'trestbps', 'chol', 'fbs',
      'restecg', 'thalach', 'exang', 'oldpeak', 'slope', 'ca', 'thal'
    ];

    let filled = 0;
    requiredInputs.forEach(id => {
      const el = document.getElementById('field-' + id);
      if (el && el.value.trim() !== '') {
        filled++;
      }
    });

    const total = requiredInputs.length;
    statFieldsCount.textContent = `${filled} / ${total}`;
    const rate = Math.round((filled / total) * 100);
    statCompletion.textContent = `${rate}%`;

    if (rate === 100) {
      statQualityBadge.className = 'badge bg-success-subtle text-success fw-bold';
      statQualityBadge.textContent = 'All Required Biomarkers Ready';
      btnRunPrediction.disabled = false;
    } else {
      statQualityBadge.className = 'badge bg-warning-subtle text-warning fw-bold';
      statQualityBadge.textContent = `${total - filled} Field(s) Incomplete`;
    }
  }

  // --- Prediction Execution ---

  async function executePrediction(e) {
    if (e) e.preventDefault();
    clearAlert();

    // Validate inputs
    const payload = buildAndValidatePayload();
    if (!payload) {
      showAlert('Please fill all mandatory Cleveland biomarkers with valid clinical values before running prediction.', 'danger');
      return;
    }

    btnRunPrediction.disabled = true;
    btnRunPrediction.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>Running AI Model Inference...';

    stepReview.classList.remove('active');
    stepReview.classList.add('completed');
    stepPredict.classList.add('active');

    try {
      const response = await fetch('/api/predictions', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...getAuthHeaders()
        },
        body: JSON.stringify(payload)
      });

      const result = await response.json();

      if (!response.ok) {
        const errorMsg = result.message || result.error || 'Prediction inference failed.';
        throw new Error(errorMsg);
      }

      if (result.guestAccessToken) {
        ApiClient.setGuestToken(result.id, result.guestAccessToken);
      }

      // Store result in sessionStorage for immediate lookup
      sessionStorage.setItem('heartrisk_current_result', JSON.stringify(result));
      sessionStorage.setItem('lastPredictionId', result.id);

      // Redirect to detailed result page with ID
      window.location.href = `/result.html?id=${result.id}`;

    } catch (err) {
      console.error('Prediction failed:', err);
      btnRunPrediction.disabled = false;
      btnRunPrediction.innerHTML = '<i class="bi bi-shield-check me-2"></i>Run AI Risk Assessment';
      stepPredict.classList.remove('active');
      stepReview.classList.add('active');
      showAlert(`Inference Error: ${err.message}`, 'danger');
    }
  }

  function buildAndValidatePayload() {
    const getVal = (id) => {
      const el = document.getElementById('field-' + id);
      return el ? el.value.trim() : '';
    };

    const patientName = getVal('patientName') || 'Clinical Patient';
    const age = parseFloat(getVal('age'));
    const sex = parseInt(getVal('sex'), 10);
    const cp = parseInt(getVal('cp'), 10);
    const trestbps = parseFloat(getVal('trestbps'));
    const chol = parseFloat(getVal('chol'));
    const fbs = parseInt(getVal('fbs'), 10);
    const restecg = parseInt(getVal('restecg'), 10);
    const thalach = parseFloat(getVal('thalach'));
    const exang = parseInt(getVal('exang'), 10);
    const oldpeak = parseFloat(getVal('oldpeak'));
    const slope = parseInt(getVal('slope'), 10);
    const ca = getVal('ca');
    const thal = getVal('thal');

    let isValid = true;

    function check(val, condition, fieldId) {
      const el = document.getElementById('field-' + fieldId);
      if (val === '' || isNaN(val) || !condition) {
        if (el) el.classList.add('is-invalid');
        isValid = false;
      } else {
        if (el) el.classList.remove('is-invalid');
      }
    }

    check(age, age >= 1 && age <= 120, 'age');
    check(sex, sex === 0 || sex === 1, 'sex');
    check(cp, cp >= 1 && cp <= 4, 'cp');
    check(trestbps, trestbps >= 50 && trestbps <= 300, 'trestbps');
    check(chol, chol >= 50 && chol <= 700, 'chol');
    check(fbs, fbs === 0 || fbs === 1, 'fbs');
    check(restecg, restecg >= 0 && restecg <= 2, 'restecg');
    check(thalach, thalach >= 40 && thalach <= 260, 'thalach');
    check(exang, exang === 0 || exang === 1, 'exang');
    check(oldpeak, oldpeak >= 0.0 && oldpeak <= 12.0, 'oldpeak');
    check(slope, slope >= 1 && slope <= 3, 'slope');

    const caEl = document.getElementById('field-ca');
    if (!['0', '1', '2', '3', '?'].includes(ca)) {
      if (caEl) caEl.classList.add('is-invalid');
      isValid = false;
    } else {
      if (caEl) caEl.classList.remove('is-invalid');
    }

    const thalEl = document.getElementById('field-thal');
    if (!['3', '6', '7', '?'].includes(thal)) {
      if (thalEl) thalEl.classList.add('is-invalid');
      isValid = false;
    } else {
      if (thalEl) thalEl.classList.remove('is-invalid');
    }

    if (!isValid) return null;

    const warnings = (extractionResult && extractionResult.warnings) ? extractionResult.warnings.join('; ') : '';
    const origVals = (extractionResult && extractionResult.extractedValues) ? extractionResult.extractedValues : {};
    const origMeta = (extractionResult && extractionResult.fieldMetadata) ? extractionResult.fieldMetadata : {};
    const finalMeta = {};
    const submittedMap = { age, sex, cp, trestbps, chol, fbs, restecg, thalach, exang, oldpeak, slope, ca, thal };
    Object.keys(submittedMap).forEach((k) => {
      const base = origMeta[k] ? { ...origMeta[k] } : { raw: null, status: 'missing', confidence: 'none' };
      const origV = origVals[k];
      const currV = submittedMap[k];
      const changed = origV !== null && origV !== undefined && String(origV) !== String(currV);
      base.manuallyEdited = changed;
      finalMeta[k] = base;
    });

    return {
      patientName: patientName,
      age: age,
      sex: sex,
      cp: cp,
      trestbps: trestbps,
      chol: chol,
      fbs: fbs,
      restecg: restecg,
      thalach: thalach,
      exang: exang,
      oldpeak: oldpeak,
      slope: slope,
      ca: ca,
      thal: thal,
      sourceType: 'MEDICAL_REPORT',
      sourceFilename: currentFile ? currentFile.name : 'medical_report.pdf',
      extractionWarnings: warnings,
      extractionMetadata: finalMeta,
      saveToHistory: !!(typeof Auth !== 'undefined' && Auth.isAuthenticated())
    };
  }

  // --- Synthetic Sample Report for Evaluators ---
  function loadSyntheticSampleReport() {
    clearAlert();
    // Simulate selection of a standard cardiology report
    const sampleBlob = new Blob([
      "CARDIOLOGY CONSULTATION REPORT\n" +
      "Patient: David Miller    Age: 63 Years    Gender: Male\n" +
      "Resting Blood Pressure: 140/90 mmHg\n" +
      "Serum Cholesterol: 254 mg/dL\n" +
      "Fasting Blood Sugar: 135 mg/dL (>120)\n" +
      "Resting ECG: Normal\n" +
      "Max Heart Rate achieved: 128 bpm\n" +
      "Chest Pain: Typical Angina\n" +
      "Exercise Angina: Yes\n" +
      "ST Depression (Oldpeak): 2.1 mm\n" +
      "Peak ST Slope: Flat\n" +
      "Fluoroscopy major vessels: 2\n" +
      "Thallium Stress: Reversible defect (Type 7)\n"
    ], { type: 'text/plain' });

    const sampleFile = new File([sampleBlob], 'Cardiology_Consult_David_Miller.txt', { type: 'text/plain' });
    
    // We can also trigger extraction with a synthetic payload directly
    const syntheticExtraction = {
      status: 'SUCCESS',
      filename: 'Cardiology_Consult_David_Miller.pdf',
      fileSizeBytes: 42800,
      extractedValues: {
        patientName: 'David Miller',
        age: 63,
        sex: 1,
        cp: 1,
        trestbps: 140,
        chol: 254,
        fbs: 1,
        restecg: 0,
        thalach: 128,
        exang: 1,
        oldpeak: 2.1,
        slope: 2,
        ca: '2',
        thal: '7'
      },
      fieldMetadata: {
        patientName: { status: 'extracted', confidence: 'high' },
        age: { status: 'extracted', confidence: 'high' },
        sex: { status: 'extracted', confidence: 'high' },
        cp: { status: 'extracted', confidence: 'high' },
        trestbps: { status: 'extracted', confidence: 'high' },
        chol: { status: 'extracted', confidence: 'high' },
        fbs: { status: 'extracted', confidence: 'high' },
        restecg: { status: 'extracted', confidence: 'high' },
        thalach: { status: 'extracted', confidence: 'high' },
        exang: { status: 'extracted', confidence: 'high' },
        oldpeak: { status: 'extracted', confidence: 'high' },
        slope: { status: 'extracted', confidence: 'high' },
        ca: { status: 'extracted', confidence: 'high' },
        thal: { status: 'extracted', confidence: 'high' }
      },
      missingFields: [],
      completionRate: 1.0,
      isReadyForInference: true,
      warnings: ['Sample cardiology panel loaded for demonstration.']
    };

    currentFile = { name: 'Cardiology_Consult_David_Miller.pdf', size: 42800 };
    previewFilename.textContent = currentFile.name;
    previewFilesize.textContent = formatBytes(currentFile.size);
    extractionResult = syntheticExtraction;
    uploadSection.classList.add('d-none');
    renderReviewStep(syntheticExtraction);
    showAlert('Preloaded sample clinical report parameters for evaluation. Review values below and click "Run AI Risk Assessment".', 'success');
  }

  // --- Helpers ---

  function getAuthHeaders() {
    const token = (typeof ApiClient !== 'undefined')
      ? ApiClient.getAuthToken()
      : localStorage.getItem('heartrisk_token');
    return token ? { 'Authorization': 'Bearer ' + token } : {};
  }

  function showAlert(msg, type = 'info') {
    if (!alertContainer) return;
    alertContainer.innerHTML = `
      <div class="alert alert-${type} alert-dismissible fade show" role="alert">
        <div class="d-flex align-items-center">
          <i class="bi bi-info-circle-fill me-2 fs-5"></i>
          <div>${escapeHtml(msg)}</div>
        </div>
        <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
      </div>
    `;
    alertContainer.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }

  function clearAlert() {
    if (alertContainer) alertContainer.innerHTML = '';
  }

  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

})();
