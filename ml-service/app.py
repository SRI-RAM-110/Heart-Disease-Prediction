import os
import io
import sys
import logging
from flask import Flask, request, jsonify
from flask_cors import CORS
import joblib
import pandas as pd
import numpy as np

# Configure logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(name)s - %(message)s'
)
logger = logging.getLogger("HeartDisease-ML-Service")

# Configuration via environment variables
BASE_DIR = os.path.dirname(os.path.abspath(__file__))
MODEL_PATH = os.getenv("MODEL_PATH", os.path.join(BASE_DIR, "models", "heart_disease_model.pkl"))
FEATURE_COLUMNS_PATH = os.getenv("FEATURE_COLUMNS_PATH", os.path.join(BASE_DIR, "models", "feature_columns.pkl"))
FLASK_PORT = int(os.getenv("FLASK_PORT", 5000))
MODEL_NAME = os.getenv("MODEL_NAME", "Gradient Boosting")
MODEL_VERSION = os.getenv("MODEL_VERSION", "1.0")
ALLOWED_ORIGINS = [
    o.strip() for o in os.getenv(
        "FLASK_ALLOWED_ORIGINS",
        "http://localhost:8080,http://127.0.0.1:8080,http://backend:8080"
    ).split(",") if o.strip()
]

# Human-readable labels for features
FEATURE_HUMAN_NAMES = {
    "age": "Age",
    "sex": "Sex",
    "cp": "Chest Pain Type",
    "trestbps": "Resting Blood Pressure",
    "chol": "Serum Cholesterol",
    "fbs": "Fasting Blood Sugar",
    "restecg": "Resting ECG Results",
    "thalach": "Max Heart Rate Achieved",
    "exang": "Exercise-Induced Angina",
    "oldpeak": "ST Depression (Exercise vs Rest)",
    "slope": "Slope of Peak Exercise ST",
    "ca_1": "1 Major Fluoroscopy Vessel",
    "ca_2": "2 Major Fluoroscopy Vessels",
    "ca_3": "3 Major Fluoroscopy Vessels",
    "ca_?": "Unknown Fluoroscopy Vessels",
    "thal_6": "Thallium Fixed Defect",
    "thal_7": "Thallium Reversible Defect",
    "thal_?": "Unknown Thallium Defect"
}

# Global state for loaded ML artifacts
model = None
feature_columns = None
inference_ready = False
model_feature_importances = []

def load_and_verify_artifacts():
    """Validates existence, loads artifacts, and verifies inference readiness at startup."""
    global model, feature_columns, inference_ready, model_feature_importances

    logger.info("Initializing ML Service artifact verification...")

    # 1. Check existence
    if not os.path.exists(MODEL_PATH):
        raise FileNotFoundError(f"Model artifact not found at {MODEL_PATH}")
    if not os.path.exists(FEATURE_COLUMNS_PATH):
        raise FileNotFoundError(f"Feature columns artifact not found at {FEATURE_COLUMNS_PATH}")

    # 2. Load artifacts using joblib
    try:
        model = joblib.load(MODEL_PATH)
        logger.info(f"Loaded model successfully: {type(model).__name__}")
    except Exception as e:
        raise RuntimeError(f"Failed to deserialize model artifact: {e}")

    try:
        feature_columns = joblib.load(FEATURE_COLUMNS_PATH)
        if not isinstance(feature_columns, list):
            raise TypeError(f"feature_columns must be a list, got {type(feature_columns)}")
        logger.info(f"Loaded {len(feature_columns)} feature columns: {feature_columns}")
    except Exception as e:
        raise RuntimeError(f"Failed to deserialize feature columns artifact: {e}")

    # 3. Verify feature count and compatibility
    expected_count = len(feature_columns)
    if hasattr(model, "n_features_in_") and model.n_features_in_ != expected_count:
        raise ValueError(
            f"Model expects {model.n_features_in_} features but feature_columns contains {expected_count}"
        )

    # 4. Extract feature importances if available
    if hasattr(model, "feature_importances_"):
        importances = model.feature_importances_
        sorted_indices = np.argsort(importances)[::-1]
        model_feature_importances = [
            {
                "feature": feature_columns[idx],
                "displayName": FEATURE_HUMAN_NAMES.get(feature_columns[idx], feature_columns[idx]),
                "importance": round(float(importances[idx]), 4),
                "rank": rank + 1
            }
            for rank, idx in enumerate(sorted_indices)
        ]
        logger.info(f"Top 3 influential features: {[f['displayName'] for f in model_feature_importances[:3]]}")

    # 5. Synthetic verification vector
    try:
        synthetic_dict = {col: 0.0 for col in feature_columns}
        # Provide typical sample values
        synthetic_dict.update({
            "age": 55, "sex": 1, "cp": 2, "trestbps": 130, "chol": 240,
            "fbs": 0, "restecg": 1, "thalach": 150, "exang": 0, "oldpeak": 1.0,
            "slope": 2, "ca_1": 0, "ca_2": 0, "ca_3": 0, "ca_?": 0,
            "thal_6": 0, "thal_7": 0, "thal_?": 0
        })
        synthetic_df = pd.DataFrame([synthetic_dict])[feature_columns]
        _ = model.predict(synthetic_df)
        if hasattr(model, "predict_proba"):
            _ = model.predict_proba(synthetic_df)
        inference_ready = True
        logger.info("Startup synthetic inference test PASSED successfully.")
    except Exception as e:
        raise RuntimeError(f"Synthetic inference test failed: {e}")

from extractor import extract_raw_text, parse_clinical_data, MAX_FILE_SIZE, is_tesseract_available

# Create Flask app
app = Flask(__name__)
CORS(app, origins=ALLOWED_ORIGINS)

# Run verification at import/startup time
load_and_verify_artifacts()

def validate_input(data):
    """Validates clinical inputs, checking types and plausible ranges."""
    errors = []
    if not isinstance(data, dict):
        return ["Request payload must be a JSON object"]

    required_fields = [
        "age", "sex", "cp", "trestbps", "chol", "fbs",
        "restecg", "thalach", "exang", "oldpeak", "slope", "ca", "thal"
    ]

    for field in required_fields:
        if field not in data or data[field] is None:
            errors.append(f"Missing required field: '{field}'")

    if errors:
        return errors

    # Numerical validation with plausible clinical boundaries
    def check_range(val, name, min_val, max_val, is_int=False):
        try:
            num = float(val)
            if is_int and not num.is_integer():
                errors.append(f"'{name}' must be an integer (received {val})")
            if num < min_val or num > max_val:
                errors.append(f"'{name}' must be between {min_val} and {max_val} (received {val})")
            return num
        except (ValueError, TypeError):
            errors.append(f"'{name}' must be a numeric value (received {val})")
            return None

    check_range(data.get("age"), "age", 1, 120)
    check_range(data.get("sex"), "sex", 0, 1, is_int=True)
    check_range(data.get("cp"), "cp", 1, 4, is_int=True)
    check_range(data.get("trestbps"), "trestbps", 50, 300)
    check_range(data.get("chol"), "chol", 50, 700)
    check_range(data.get("fbs"), "fbs", 0, 1, is_int=True)
    check_range(data.get("restecg"), "restecg", 0, 2, is_int=True)
    check_range(data.get("thalach"), "thalach", 40, 260)
    check_range(data.get("exang"), "exang", 0, 1, is_int=True)
    check_range(data.get("oldpeak"), "oldpeak", 0.0, 12.0)
    check_range(data.get("slope"), "slope", 1, 3, is_int=True)

    # ca validation: 0, 1, 2, 3 or '?'
    ca_raw = str(data.get("ca")).strip()
    if ca_raw not in ["0", "1", "2", "3", "?", "-1"]:
        errors.append(f"'ca' must be 0, 1, 2, 3, or '?' (received {data.get('ca')})")

    # thal validation: 3 (normal), 6 (fixed), 7 (reversible) or '?'
    thal_raw = str(data.get("thal")).strip()
    if thal_raw not in ["3", "6", "7", "?", "-1"]:
        errors.append(f"'thal' must be 3 (normal), 6 (fixed defect), 7 (reversible defect), or '?' (received {data.get('thal')})")

    return errors

def construct_feature_vector(data):
    """
    Transforms raw clinical inputs into the exact 18-element feature vector
    matching feature_columns.pkl with drop_first=True dummy encoding.
    """
    ca_raw = str(data.get("ca")).strip()
    thal_raw = str(data.get("thal")).strip()

    # Base features
    vector_dict = {
        "age": float(data["age"]),
        "sex": float(data["sex"]),
        "cp": float(data["cp"]),
        "trestbps": float(data["trestbps"]),
        "chol": float(data["chol"]),
        "fbs": float(data["fbs"]),
        "restecg": float(data["restecg"]),
        "thalach": float(data["thalach"]),
        "exang": float(data["exang"]),
        "oldpeak": float(data["oldpeak"]),
        "slope": float(data["slope"]),
        # ca dummy columns: ca=0 is the dropped baseline
        "ca_1": 1.0 if ca_raw == "1" else 0.0,
        "ca_2": 1.0 if ca_raw == "2" else 0.0,
        "ca_3": 1.0 if ca_raw == "3" else 0.0,
        "ca_?": 1.0 if ca_raw in ["?", "-1"] else 0.0,
        # thal dummy columns: thal=3 is the dropped baseline
        "thal_6": 1.0 if thal_raw == "6" else 0.0,
        "thal_7": 1.0 if thal_raw == "7" else 0.0,
        "thal_?": 1.0 if thal_raw in ["?", "-1"] else 0.0,
    }

    # Ensure exact column ordering as required by the model
    df_input = pd.DataFrame([vector_dict])[feature_columns]
    return df_input

@app.route("/health", methods=["GET"])
def health_check():
    """Health check endpoint indicating model readiness, feature count, and OCR availability."""
    return jsonify({
        "status": "UP",
        "service": "Heart Disease Prediction ML Inference Service",
        "modelLoaded": model is not None,
        "featureColumnsLoaded": feature_columns is not None,
        "featureCount": len(feature_columns) if feature_columns else 0,
        "inferenceReady": inference_ready,
        "tesseractAvailable": is_tesseract_available(),
        "modelName": MODEL_NAME,
        "modelVersion": MODEL_VERSION
    }), 200

@app.route("/extract-report", methods=["POST"])
def extract_report():
    """
    Accepts uploaded medical report file (PDF, DOCX, DOC, JPG, JPEG, PNG),
    extracts document text safely, parses clinical values matching the Cleveland schema,
    and returns structured extraction metrics with missing-field alerts and review status.
    """
    if "file" not in request.files:
        return jsonify({
            "error": "No file uploaded. Please upload a file with the multipart key 'file'."
        }), 400

    uploaded_file = request.files["file"]
    filename = uploaded_file.filename or "unknown_file"

    if not filename or filename.strip() == "":
        return jsonify({
            "error": "Invalid or empty filename."
        }), 400

    file_bytes = uploaded_file.read()
    file_size = len(file_bytes)

    if file_size > MAX_FILE_SIZE:
        return jsonify({
            "error": f"Uploaded file size ({file_size} bytes) exceeds maximum allowable limit of {MAX_FILE_SIZE} bytes ({MAX_FILE_SIZE // (1024*1024)} MB)."
        }), 413

    if file_size == 0:
        return jsonify({
            "error": "Uploaded file is empty (0 bytes)."
        }), 400

    try:
        raw_text, extraction_warnings = extract_raw_text(file_bytes, filename)
        if not raw_text or not raw_text.strip():
            return jsonify({
                "error": "No readable text could be extracted from the document.",
                "details": extraction_warnings or ["The document may be an empty or low-quality scanned image."]
            }), 422

        parsed_data = parse_clinical_data(raw_text)
        if extraction_warnings:
            parsed_data["warnings"].extend(extraction_warnings)

        return jsonify({
            "status": "SUCCESS",
            "filename": filename,
            "fileSizeBytes": file_size,
            "extractedValues": parsed_data["extractedValues"],
            "fieldMetadata": parsed_data["fieldMetadata"],
            "missingFields": parsed_data["missingFields"],
            "completionRate": parsed_data["completionRate"],
            "isReadyForInference": parsed_data["isReadyForInference"],
            "warnings": parsed_data["warnings"]
        }), 200

    except ValueError as ve:
        logger.warning(f"Validation error extracting document '{filename}': {ve}")
        return jsonify({
            "error": "Document validation or parsing error.",
            "message": str(ve)
        }), 400
    except RuntimeError as re_err:
        logger.warning(f"Runtime restriction extracting document '{filename}': {re_err}")
        return jsonify({
            "error": "Extraction requirement unmet.",
            "message": str(re_err)
        }), 422
    except Exception as e:
        logger.error(f"Unexpected error processing document '{filename}': {e}", exc_info=True)
        return jsonify({
            "error": "An error occurred while processing the medical report.",
            "message": "Internal document processing error."
        }), 500

@app.route("/model-info", methods=["GET"])
def model_info():
    """Returns model metadata, feature importance, and verified evaluation status."""
    return jsonify({
        "modelName": MODEL_NAME,
        "modelVersion": MODEL_VERSION,
        "algorithm": type(model).__name__,
        "hyperparameters": {
            "learning_rate": getattr(model, "learning_rate", None),
            "max_depth": getattr(model, "max_depth", None),
            "n_estimators": getattr(model, "n_estimators", None),
            "random_state": getattr(model, "random_state", None)
        },
        "decisionThreshold": 0.50,
        "featureCount": len(feature_columns),
        "features": feature_columns,
        "featureImportances": model_feature_importances,
        "researchMetrics": {
            "dataset": "UCI Cleveland Heart Disease (303 records, 14 raw attributes)",
            "gridSearchCvAccuracy": 0.8011,
            "baselineUntunedTestAccuracy": 0.9016,
            "tunedModelTestMetricsStatus": "PENDING_REVALIDATION_DATASET_REQUIRED",
            "note": "Serialized model is the GridSearchCV best_estimator_ (max_depth=2, n_estimators=50, 5-fold CV=80.11%). The 90.16% test accuracy in the research notebook was from the untuned max_depth=3, n_estimators=100 baseline."
        }
    }), 200

def run_single_inference(data):
    """Run validated feature construction and model inference for one patient record."""
    input_matrix = construct_feature_vector(data)
    raw_pred = int(model.predict(input_matrix)[0])

    if hasattr(model, "predict_proba"):
        probs = model.predict_proba(input_matrix)[0]
        probability = round(float(probs[1]), 4)
    else:
        probability = 1.0 if raw_pred == 1 else 0.0

    label = "Heart Disease Detected" if raw_pred == 1 else "No Heart Disease Detected"
    risk_level = "High Risk" if raw_pred == 1 else "Low Risk"
    return {
        "prediction": raw_pred,
        "label": label,
        "probability": probability,
        "riskLevel": risk_level,
    }


@app.route("/predict", methods=["POST"])
def predict():
    """
    Inference endpoint. Accepts raw patient clinical parameters,
    validates them, formats the exact feature vector, and predicts heart disease risk.
    """
    if not inference_ready:
        return jsonify({
            "error": "ML Service is not ready to perform inference.",
            "status": "DOWN"
        }), 503

    try:
        data = request.get_json(force=True, silent=True)
        if not data:
            return jsonify({"error": "Empty or invalid JSON body provided."}), 400

        validation_errors = validate_input(data)
        if validation_errors:
            logger.warning(f"Validation failed for request: {validation_errors}")
            return jsonify({
                "error": "Invalid clinical parameters provided.",
                "details": validation_errors
            }), 400

        result = run_single_inference(data)
        logger.info(f"Prediction generated: label='{result['label']}', proba={result['probability']}")

        return jsonify({
            "prediction": result["prediction"],
            "label": result["label"],
            "probability": result["probability"],
            "riskLevel": result["riskLevel"],
            "model": MODEL_NAME,
            "modelVersion": MODEL_VERSION,
            "featureImportance": model_feature_importances[:5]
        }), 200

    except Exception as e:
        logger.error(f"Unexpected error during prediction: {e}", exc_info=True)
        return jsonify({
            "error": "An internal ML inference error occurred.",
            "message": "Internal ML inference error."
        }), 500


MAX_BULK_ROWS = 500
CLINICAL_FIELDS = [
    "age", "sex", "cp", "trestbps", "chol", "fbs",
    "restecg", "thalach", "exang", "oldpeak", "slope", "ca", "thal"
]


def _normalize_col(name):
    return str(name).strip().lower().replace("_", "").replace(" ", "").replace("-", "")


def _clean_cell(val):
    if val is None or pd.isna(val):
        return None
    if isinstance(val, (float, np.floating)) and float(val).is_integer():
        return int(val)
    return val


@app.route("/predict-bulk", methods=["POST"])
def predict_bulk():
    """
    Bulk inference endpoint. Accepts a CSV or Excel (.xlsx/.xls) file,
    validates and scores each row without persisting to any database,
    and returns per-row predictions plus summary counts.
    """
    if not inference_ready:
        return jsonify({"error": "ML Service is not ready to perform inference.", "status": "DOWN"}), 503

    if "file" not in request.files:
        return jsonify({"error": "No file uploaded. Please upload a file with the multipart key 'file'."}), 400

    uploaded_file = request.files["file"]
    filename = uploaded_file.filename or ""
    if not filename.strip():
        return jsonify({"error": "Invalid or empty filename."}), 400

    lower_name = filename.lower()
    if not (lower_name.endswith(".csv") or lower_name.endswith(".xlsx") or lower_name.endswith(".xls")):
        return jsonify({"error": "Unsupported file format. Please upload a CSV (.csv) or Excel (.xlsx, .xls) file."}), 400

    file_bytes = uploaded_file.read()
    if len(file_bytes) == 0:
        return jsonify({"error": "Uploaded file is empty (0 bytes)."}), 400
    if len(file_bytes) > MAX_FILE_SIZE:
        return jsonify({"error": f"Uploaded file exceeds maximum limit of {MAX_FILE_SIZE // (1024 * 1024)} MB."}), 413

    try:
        buf = io.BytesIO(file_bytes)
        if lower_name.endswith(".csv"):
            df = pd.read_csv(buf)
        else:
            df = pd.read_excel(buf, engine="openpyxl")
    except Exception as e:
        logger.warning(f"Failed to parse bulk file '{filename}': {e}")
        return jsonify({"error": f"Could not parse spreadsheet '{filename}'. Verify it is a valid CSV or Excel file."}), 400

    if df.empty:
        return jsonify({"error": "The uploaded file contains no data rows."}), 400
    if len(df) > MAX_BULK_ROWS:
        return jsonify({"error": f"Bulk upload is limited to {MAX_BULK_ROWS} rows per file (received {len(df)})."}), 400

    col_map = {_normalize_col(c): c for c in df.columns}
    patient_col = next((col_map[k] for k in ("patientname", "name", "patient") if k in col_map), None)

    results = []
    success_count = 0
    error_count = 0
    high_risk_count = 0
    low_risk_count = 0

    for idx, row in df.iterrows():
        row_num = int(idx) + 1
        patient_val = _clean_cell(row[patient_col]) if patient_col else None
        patient_name = str(patient_val).strip() if patient_val is not None and str(patient_val).strip() else f"Patient #{row_num}"

        row_inputs = {}
        for field in CLINICAL_FIELDS:
            src_col = col_map.get(field)
            raw_val = _clean_cell(row[src_col]) if src_col is not None else None
            if field in ("ca", "thal") and raw_val is not None:
                raw_val = str(raw_val).strip()
            row_inputs[field] = raw_val

        validation_errors = validate_input(row_inputs)
        if validation_errors:
            error_count += 1
            results.append({
                "rowNumber": row_num,
                "patientName": patient_name,
                "status": "ERROR",
                "prediction": None,
                "probability": None,
                "label": None,
                "riskLevel": None,
                "errors": validation_errors,
                "inputs": row_inputs,
            })
            continue

        inf = run_single_inference(row_inputs)
        success_count += 1
        if inf["prediction"] == 1:
            high_risk_count += 1
        else:
            low_risk_count += 1

        results.append({
            "rowNumber": row_num,
            "patientName": patient_name,
            "status": "SUCCESS",
            "prediction": inf["prediction"],
            "probability": inf["probability"],
            "label": inf["label"],
            "riskLevel": inf["riskLevel"],
            "errors": [],
            "inputs": row_inputs,
        })

    return jsonify({
        "status": "SUCCESS",
        "filename": filename,
        "totalRows": len(df),
        "successCount": success_count,
        "errorCount": error_count,
        "highRiskCount": high_risk_count,
        "lowRiskCount": low_risk_count,
        "modelName": MODEL_NAME,
        "modelVersion": MODEL_VERSION,
        "results": results,
    }), 200

if __name__ == "__main__":
    logger.info(f"Starting Flask ML Service on port {FLASK_PORT}...")
    app.run(host="0.0.0.0", port=FLASK_PORT, debug=False)
