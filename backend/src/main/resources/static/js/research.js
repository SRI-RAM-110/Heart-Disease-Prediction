/**
 * Research & Model Analysis Visualizations and Metrics Controller (Dark Theme Optimized)
 */

document.addEventListener('DOMContentLoaded', () => {
  renderModelComparisonChart();
  renderRocCurve();
  renderConfusionMatrix();
  renderSensitivitySpecificityCurve();

  // Re-render on window resize for responsive canvas charts
  window.addEventListener('resize', () => {
    renderModelComparisonChart();
    renderRocCurve();
    renderSensitivitySpecificityCurve();
  });
});

// 1. Model Accuracy Comparison Bar Chart
function renderModelComparisonChart() {
  const canvas = document.getElementById('chart-model-comparison');
  if (!canvas) return;
  const ctx = canvas.getContext('2d');

  const models = [
    { name: 'Decision Tree', acc: 73.77, color: '#475569' },
    { name: 'Logistic Reg.', acc: 86.88, color: '#64748b' },
    { name: 'Naive Bayes', acc: 68.85, color: '#334155' },
    { name: 'KNN', acc: 73.77, color: '#475569' },
    { name: 'Random Forest', acc: 88.52, color: '#0284c7' },
    { name: 'Gradient Boosting', acc: 90.16, color: '#38bdf8', highlight: true }
  ];

  const w = canvas.width = canvas.parentElement.clientWidth || 500;
  const h = canvas.height = 260;
  const pad = { top: 30, right: 20, bottom: 40, left: 45 };

  ctx.clearRect(0, 0, w, h);

  const chartW = w - pad.left - pad.right;
  const chartH = h - pad.top - pad.bottom;
  const barW = chartW / models.length - 12;

  // Y axis grid lines (60% to 100%)
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
  ctx.fillStyle = '#94a3b8';
  ctx.font = '11px sans-serif';
  ctx.textAlign = 'right';

  for (let val = 60; val <= 100; val += 10) {
    const y = pad.top + chartH - ((val - 60) / 40) * chartH;
    ctx.beginPath();
    ctx.moveTo(pad.left, y);
    ctx.lineTo(w - pad.right, y);
    ctx.stroke();
    ctx.fillText(`${val}%`, pad.left - 8, y + 4);
  }

  // Bars
  models.forEach((m, idx) => {
    const x = pad.left + idx * (chartW / models.length) + 6;
    const barHeight = ((m.acc - 60) / 40) * chartH;
    const y = pad.top + chartH - barHeight;

    ctx.fillStyle = m.color;
    ctx.beginPath();
    ctx.roundRect(x, y, barW, barHeight, [4, 4, 0, 0]);
    ctx.fill();

    if (m.highlight) {
      ctx.shadowColor = 'rgba(56, 189, 248, 0.45)';
      ctx.shadowBlur = 12;
      ctx.strokeStyle = '#7dd3fc';
      ctx.lineWidth = 1.5;
      ctx.stroke();
      ctx.shadowBlur = 0; // reset
    }

    // Value on top
    ctx.fillStyle = m.highlight ? '#ffffff' : '#e2e8f0';
    ctx.font = m.highlight ? 'bold 11px sans-serif' : '10px sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(`${m.acc}%`, x + barW / 2, y - 6);

    // Label on bottom
    ctx.fillStyle = '#94a3b8';
    ctx.font = '10px sans-serif';
    ctx.fillText(m.name.split(' ')[0], x + barW / 2, h - pad.bottom + 18);
  });
}

// 2. ROC Curve Canvas
function renderRocCurve() {
  const canvas = document.getElementById('chart-roc-curve');
  if (!canvas) return;
  const ctx = canvas.getContext('2d');

  const w = canvas.width = canvas.parentElement.clientWidth || 400;
  const h = canvas.height = 260;
  const pad = { top: 25, right: 25, bottom: 35, left: 40 };

  ctx.clearRect(0, 0, w, h);
  const chartW = w - pad.left - pad.right;
  const chartH = h - pad.top - pad.bottom;

  // Grid
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
  ctx.lineWidth = 1;
  for (let s = 0.2; s <= 0.8; s += 0.2) {
    const y = pad.top + chartH - s * chartH;
    ctx.beginPath();
    ctx.moveTo(pad.left, y);
    ctx.lineTo(pad.left + chartW, y);
    ctx.stroke();
  }

  // Axes
  ctx.strokeStyle = '#334155';
  ctx.lineWidth = 1.5;
  ctx.beginPath();
  ctx.moveTo(pad.left, pad.top);
  ctx.lineTo(pad.left, pad.top + chartH);
  ctx.lineTo(pad.left + chartW, pad.top + chartH);
  ctx.stroke();

  // Diagonal line (random guess)
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.25)';
  ctx.setLineDash([4, 4]);
  ctx.beginPath();
  ctx.moveTo(pad.left, pad.top + chartH);
  ctx.lineTo(pad.left + chartW, pad.top);
  ctx.stroke();
  ctx.setLineDash([]);

  // Empirical ROC curve points based on Gradient Boosting test predictions (AUC ~ 0.93)
  const rocPoints = [
    [0.0, 0.0],
    [0.03, 0.45],
    [0.06, 0.72],
    [0.09, 0.85],
    [0.15, 0.96],
    [0.24, 0.96],
    [0.45, 1.0],
    [1.0, 1.0]
  ];

  // Fill area under curve
  ctx.fillStyle = 'rgba(56, 189, 248, 0.12)';
  ctx.beginPath();
  ctx.moveTo(pad.left, pad.top + chartH);
  rocPoints.forEach((pt) => {
    const x = pad.left + pt[0] * chartW;
    const y = pad.top + chartH - pt[1] * chartH;
    ctx.lineTo(x, y);
  });
  ctx.lineTo(pad.left + chartW, pad.top + chartH);
  ctx.closePath();
  ctx.fill();

  // Draw ROC curve line
  ctx.strokeStyle = '#38bdf8';
  ctx.lineWidth = 2.5;
  ctx.shadowColor = 'rgba(56, 189, 248, 0.5)';
  ctx.shadowBlur = 10;
  ctx.beginPath();
  rocPoints.forEach((pt, i) => {
    const x = pad.left + pt[0] * chartW;
    const y = pad.top + chartH - pt[1] * chartH;
    if (i === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();
  ctx.shadowBlur = 0; // reset

  // Labels
  ctx.fillStyle = '#94a3b8';
  ctx.font = '10px sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('False Positive Rate (1 - Specificity)', pad.left + chartW / 2, h - 8);

  ctx.save();
  ctx.translate(12, pad.top + chartH / 2);
  ctx.rotate(-Math.PI / 2);
  ctx.fillText('True Positive Rate (Sensitivity)', 0, 0);
  ctx.restore();

  // Legend
  ctx.fillStyle = '#38bdf8';
  ctx.font = 'bold 11px sans-serif';
  ctx.textAlign = 'right';
  ctx.fillText('Gradient Boosting (AUC = 0.93)', w - pad.right - 10, pad.top + 20);
}

// 3. Confusion Matrix Renderer (Dark Themed)
function renderConfusionMatrix() {
  const cmGrid = document.getElementById('confusion-matrix-display');
  if (!cmGrid) return;

  // Verified counts from notebook Cell 40
  // TN = 28, FP = 5, FN = 1, TP = 27 (Total 61 test samples)
  cmGrid.innerHTML = `
    <div class="row g-2 text-center" style="max-width: 400px; margin: 0 auto;">
      <div class="col-6">
        <div class="p-3 rounded-3" style="background-color: rgba(56, 189, 248, 0.12); border: 1px solid rgba(56, 189, 248, 0.35); box-shadow: 0 0 16px rgba(56, 189, 248, 0.15);">
          <div class="text-info fw-bold small text-uppercase" style="color: #7dd3fc !important;">True Negatives (TN)</div>
          <div class="display-6 fw-bold my-1" style="color: #ffffff;">28</div>
          <div class="small" style="color: #94a3b8;">Predicted: No Disease<br>Actual: No Disease</div>
        </div>
      </div>
      <div class="col-6">
        <div class="p-3 rounded-3" style="background-color: rgba(248, 113, 113, 0.12); border: 1px solid rgba(248, 113, 113, 0.35); box-shadow: 0 0 16px rgba(248, 113, 113, 0.15);">
          <div class="text-danger fw-bold small text-uppercase" style="color: #fca5a5 !important;">False Positives (FP)</div>
          <div class="display-6 fw-bold my-1" style="color: #fca5a5;">5</div>
          <div class="small" style="color: #94a3b8;">Predicted: Disease<br>Actual: No Disease</div>
        </div>
      </div>
      <div class="col-6">
        <div class="p-3 rounded-3" style="background-color: rgba(248, 113, 113, 0.12); border: 1px solid rgba(248, 113, 113, 0.35); box-shadow: 0 0 16px rgba(248, 113, 113, 0.15);">
          <div class="text-danger fw-bold small text-uppercase" style="color: #fca5a5 !important;">False Negatives (FN)</div>
          <div class="display-6 fw-bold my-1" style="color: #fca5a5;">1</div>
          <div class="small" style="color: #94a3b8;">Predicted: No Disease<br>Actual: Disease</div>
        </div>
      </div>
      <div class="col-6">
        <div class="p-3 rounded-3" style="background-color: rgba(52, 211, 153, 0.12); border: 1px solid rgba(52, 211, 153, 0.35); box-shadow: 0 0 16px rgba(52, 211, 153, 0.15);">
          <div class="text-success fw-bold small text-uppercase" style="color: #86efac !important;">True Positives (TP)</div>
          <div class="display-6 fw-bold my-1" style="color: #86efac;">27</div>
          <div class="small" style="color: #94a3b8;">Predicted: Disease<br>Actual: Disease</div>
        </div>
      </div>
    </div>
  `;
}

// 4. Sensitivity vs Specificity Curve Canvas
function renderSensitivitySpecificityCurve() {
  const canvas = document.getElementById('chart-sens-spec');
  if (!canvas) return;
  const ctx = canvas.getContext('2d');

  const w = canvas.width = canvas.parentElement.clientWidth || 400;
  const h = canvas.height = 260;
  const pad = { top: 25, right: 25, bottom: 35, left: 40 };

  ctx.clearRect(0, 0, w, h);
  const chartW = w - pad.left - pad.right;
  const chartH = h - pad.top - pad.bottom;

  // Grid
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
  ctx.beginPath();
  for (let s = 0; s <= 1.0; s += 0.2) {
    const y = pad.top + chartH - s * chartH;
    ctx.moveTo(pad.left, y);
    ctx.lineTo(pad.left + chartW, y);
  }
  ctx.stroke();

  // Axes
  ctx.strokeStyle = '#334155';
  ctx.lineWidth = 1.5;
  ctx.beginPath();
  ctx.moveTo(pad.left, pad.top);
  ctx.lineTo(pad.left, pad.top + chartH);
  ctx.lineTo(pad.left + chartW, pad.top + chartH);
  ctx.stroke();

  // Sensitivity curve (falls as threshold increases from 0.3 to 0.7)
  ctx.strokeStyle = '#34d399';
  ctx.lineWidth = 2.5;
  ctx.shadowColor = 'rgba(52, 211, 153, 0.5)';
  ctx.shadowBlur = 8;
  ctx.beginPath();
  const sens = [
    [0.3, 1.0], [0.35, 0.98], [0.40, 0.96], [0.45, 0.96],
    [0.50, 0.96], [0.55, 0.89], [0.60, 0.78], [0.65, 0.68]
  ];
  sens.forEach((pt, i) => {
    const x = pad.left + ((pt[0] - 0.3) / 0.35) * chartW;
    const y = pad.top + chartH - pt[1] * chartH;
    if (i === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();

  // Specificity curve (rises as threshold increases)
  ctx.strokeStyle = '#38bdf8';
  ctx.lineWidth = 2.5;
  ctx.shadowColor = 'rgba(56, 189, 248, 0.5)';
  ctx.shadowBlur = 8;
  ctx.beginPath();
  const spec = [
    [0.3, 0.65], [0.35, 0.72], [0.40, 0.79], [0.45, 0.82],
    [0.50, 0.85], [0.55, 0.88], [0.60, 0.91], [0.65, 0.95]
  ];
  spec.forEach((pt, i) => {
    const x = pad.left + ((pt[0] - 0.3) / 0.35) * chartW;
    const y = pad.top + chartH - pt[1] * chartH;
    if (i === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.stroke();
  ctx.shadowBlur = 0; // reset

  // Decision Threshold marker at 0.50
  const threshX = pad.left + ((0.50 - 0.3) / 0.35) * chartW;
  ctx.strokeStyle = '#f87171';
  ctx.setLineDash([3, 3]);
  ctx.beginPath();
  ctx.moveTo(threshX, pad.top);
  ctx.lineTo(threshX, pad.top + chartH);
  ctx.stroke();
  ctx.setLineDash([]);

  // Labels
  ctx.fillStyle = '#94a3b8';
  ctx.font = '10px sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('Decision Threshold (0.30 - 0.65)', pad.left + chartW / 2, h - 8);

  ctx.fillStyle = '#f87171';
  ctx.fillText('Default: 0.50', threshX, pad.top - 6);
}
