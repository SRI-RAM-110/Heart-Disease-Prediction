import pytest
import json
from app import app, feature_columns

@pytest.fixture
def client():
    app.config["TESTING"] = True
    with app.test_client() as client:
        yield client

def test_health_endpoint(client):
    response = client.get("/health")
    assert response.status_code == 200
    data = response.get_json()
    assert data["status"] == "UP"
    assert data["modelLoaded"] is True
    assert data["featureColumnsLoaded"] is True
    assert data["featureCount"] == 18
    assert data["inferenceReady"] is True
    assert data["modelName"] == "Gradient Boosting"

def test_model_info_endpoint(client):
    response = client.get("/model-info")
    assert response.status_code == 200
    data = response.get_json()
    assert data["featureCount"] == 18
    assert len(data["featureImportances"]) == 18
    assert data["decisionThreshold"] == 0.50
    assert data["researchMetrics"]["gridSearchCvAccuracy"] == 0.8011
    assert data["researchMetrics"]["baselineUntunedTestAccuracy"] == 0.9016

def test_predict_high_risk_patient(client):
    high_risk_payload = {
        "age": 67,
        "sex": 1,
        "cp": 4,         # asymptomatic (high risk)
        "trestbps": 160,
        "chol": 286,
        "fbs": 0,
        "restecg": 2,
        "thalach": 108,  # low max heart rate
        "exang": 1,      # exercise angina
        "oldpeak": 2.5,  # high ST depression
        "slope": 2,
        "ca": 2,         # 2 vessels
        "thal": 7        # reversible defect
    }
    response = client.post("/predict", json=high_risk_payload)
    assert response.status_code == 200
    data = response.get_json()
    assert data["prediction"] == 1
    assert data["label"] == "Heart Disease Detected"
    assert data["probability"] > 0.5
    assert data["riskLevel"] == "High Risk"
    assert data["model"] == "Gradient Boosting"

def test_predict_low_risk_patient(client):
    low_risk_payload = {
        "age": 37,
        "sex": 0,
        "cp": 2,         # atypical angina (mild)
        "trestbps": 115,
        "chol": 180,
        "fbs": 0,
        "restecg": 0,
        "thalach": 175,  # high max heart rate
        "exang": 0,      # no exercise angina
        "oldpeak": 0.0,  # no ST depression
        "slope": 1,
        "ca": 0,         # 0 vessels
        "thal": 3        # normal thal
    }
    response = client.post("/predict", json=low_risk_payload)
    assert response.status_code == 200
    data = response.get_json()
    assert data["prediction"] == 0
    assert data["label"] == "No Heart Disease Detected"
    assert data["probability"] < 0.5
    assert data["riskLevel"] == "Low Risk"

def test_predict_validation_error_missing_field(client):
    incomplete_payload = {
        "age": 45,
        "sex": 1
        # missing remaining fields
    }
    response = client.post("/predict", json=incomplete_payload)
    assert response.status_code == 400
    data = response.get_json()
    assert "Invalid clinical parameters" in data["error"]
    assert len(data["details"]) > 0

def test_predict_validation_error_out_of_range(client):
    invalid_payload = {
        "age": 250,      # invalid age
        "sex": 1,
        "cp": 9,         # invalid cp
        "trestbps": 120,
        "chol": 200,
        "fbs": 0,
        "restecg": 0,
        "thalach": 150,
        "exang": 0,
        "oldpeak": 1.0,
        "slope": 2,
        "ca": 8,         # invalid ca
        "thal": 9        # invalid thal
    }
    response = client.post("/predict", json=invalid_payload)
    assert response.status_code == 400
    data = response.get_json()
    assert len(data["details"]) >= 4

import io
import fitz
import docx

def create_sample_pdf(text: str) -> bytes:
    doc = fitz.open()
    page = doc.new_page()
    page.insert_text((50, 72), text)
    buf = doc.tobytes()
    doc.close()
    return buf

def create_sample_docx(text: str) -> bytes:
    doc = docx.Document()
    for line in text.split("\n"):
        doc.add_paragraph(line)
    buf = io.BytesIO()
    doc.save(buf)
    return buf.getvalue()

SAMPLE_CLINICAL_REPORT = """
CARDIOLOGY CLINICAL SUMMARY REPORT
Patient: John Doe    Age: 62 Years    Gender: Male
Vitals & Labs:
Blood Pressure: 145/88 mmHg
Total Cholesterol: 242 mg/dL
Fasting Blood Sugar: 110 mg/dL
Resting ECG: Normal (Code 0)
Max Heart Rate achieved: 132 bpm
Chest Pain: Atypical Angina (Type 2)
Exercise Induced Angina: No
ST Depression (Oldpeak): 1.5 mm
Slope of peak exercise ST segment: Flat (Type 2)
Major vessels colored by fluoroscopy: 1 vessel
Thallium Stress Test: Reversible defect (Type 7)
"""

def test_extract_report_pdf(client):
    pdf_bytes = create_sample_pdf(SAMPLE_CLINICAL_REPORT)
    data = {
        "file": (io.BytesIO(pdf_bytes), "cardio_report.pdf")
    }
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    assert res["status"] == "SUCCESS"
    assert res["filename"] == "cardio_report.pdf"
    
    extracted = res["extractedValues"]
    assert extracted["age"] == 62
    assert extracted["sex"] == 1
    assert extracted["cp"] == 2
    assert extracted["trestbps"] == 145
    assert extracted["chol"] == 242
    assert extracted["fbs"] == 0
    assert extracted["restecg"] == 0
    assert extracted["thalach"] == 132
    assert extracted["exang"] == 0
    assert extracted["oldpeak"] == 1.5
    assert extracted["slope"] == 2
    assert extracted["ca"] == "1"
    assert extracted["thal"] == "7"
    assert len(res["missingFields"]) == 0

def test_extract_report_docx(client):
    docx_bytes = create_sample_docx(SAMPLE_CLINICAL_REPORT)
    data = {
        "file": (io.BytesIO(docx_bytes), "cardio_report.docx")
    }
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    assert res["status"] == "SUCCESS"
    assert res["filename"] == "cardio_report.docx"
    assert res["extractedValues"]["age"] == 62
    assert res["extractedValues"]["chol"] == 242

def test_extract_report_unit_conversion(client):
    report_mmol = """
    Patient: Jane Smith    Age: 55    Gender: Female
    Total Cholesterol: 5.2 mmol/L
    Resting Blood Pressure: 130 mmHg
    """
    pdf_bytes = create_sample_pdf(report_mmol)
    data = {"file": (io.BytesIO(pdf_bytes), "report_mmol.pdf")}
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    assert res["extractedValues"]["chol"] == 201.1
    assert any("201.1 mg/dl" in w for w in res["warnings"])

def test_extract_report_missing_fields_tracked(client):
    sparse_report = "Patient Age: 48    Gender: Male    Blood Pressure: 120 mmHg"
    pdf_bytes = create_sample_pdf(sparse_report)
    data = {"file": (io.BytesIO(pdf_bytes), "sparse.pdf")}
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    assert res["extractedValues"]["age"] == 48
    assert res["extractedValues"]["sex"] == 1
    assert res["extractedValues"]["trestbps"] == 120
    assert "chol" in res["missingFields"]
    assert "thalach" in res["missingFields"]
    assert len(res["missingFields"]) > 5

def test_extract_report_corrupted_pdf_rejected(client):
    fake_pdf = b"NOT_A_REAL_PDF_DATA"
    data = {"file": (io.BytesIO(fake_pdf), "fake.pdf")}
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 400
    res = response.get_json()
    assert "error" in res
    assert "Corrupted or invalid PDF" in res.get("message", "")

def test_extract_report_oversized_rejected(client):
    oversized = b"%PDF-1.4\n" + b"0" * (13 * 1024 * 1024)
    data = {"file": (io.BytesIO(oversized), "oversized.pdf")}
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 413
    res = response.get_json()
    assert "exceeds" in res["error"]

def test_extract_report_unsupported_extension_rejected(client):
    data = {"file": (io.BytesIO(b"hello world"), "notes.exe")}
    response = client.post("/extract-report", data=data, content_type="multipart/form-data")
    assert response.status_code == 400
    res = response.get_json()
    assert "Unsupported file extension" in res.get("message", "")

def test_predict_bulk_csv_mixed_rows(client):
    csv_text = (
        "patientName,age,sex,cp,trestbps,chol,fbs,restecg,thalach,exang,oldpeak,slope,ca,thal\n"
        "High Risk Patient,67,1,4,160,286,0,2,108,1,2.5,2,2,7\n"
        "Low Risk Patient,37,0,2,115,180,0,0,175,0,0.0,1,0,3\n"
        "Invalid Row,250,1,4,160,286,0,2,108,1,2.5,2,2,7\n"
    ).encode("utf-8")
    response = client.post("/predict-bulk", data={"file": (io.BytesIO(csv_text), "patients.csv")}, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    assert res["totalRows"] == 3
    assert res["successCount"] == 2
    assert res["errorCount"] == 1
    assert res["highRiskCount"] == 1
    assert res["lowRiskCount"] == 1
    assert res["results"][0]["riskLevel"] == "High Risk"
    assert res["results"][1]["riskLevel"] == "Low Risk"
    assert res["results"][2]["status"] == "ERROR"

def test_predict_bulk_excel_xlsx(client):
    import pandas as pd
    df = pd.DataFrame([{
        "patientName": "Excel Patient",
        "age": 63, "sex": 1, "cp": 1, "trestbps": 140, "chol": 254,
        "fbs": 1, "restecg": 0, "thalach": 128, "exang": 1, "oldpeak": 2.1,
        "slope": 2, "ca": 2, "thal": 7
    }])
    buf = io.BytesIO()
    df.to_excel(buf, index=False, engine="openpyxl")
    buf.seek(0)
    response = client.post("/predict-bulk", data={"file": (buf, "patients.xlsx")}, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    assert res["totalRows"] == 1
    assert res["successCount"] == 1
    assert res["results"][0]["patientName"] == "Excel Patient"
    assert res["results"][0]["prediction"] == 1

def test_predict_bulk_unsupported_extension(client):
    response = client.post("/predict-bulk", data={"file": (io.BytesIO(b"abc"), "patients.txt")}, content_type="multipart/form-data")
    assert response.status_code == 400

def test_extract_report_table_layout_and_page_header(client):
    text = (
        "Page 1\n"
        "The patient history is fictional.\n"
        "Patient name\nAlex Morgan\n"
        "Age\n54 years\n"
        "Biological sex\nMale\n"
        "Resting Blood Pressure (trestbps)\n138 mmHg\n"
        "Serum Cholesterol (chol)\n228 mg/dL\n"
        "Fasting Blood Sugar (fbs)\n108 mg/dL; category = 0\n"
        "Chest Pain Type (cp)\n2: Atypical angina\n"
        "Resting Electrocardiogram (restecg)\n0: Normal\n"
        "Exercise-Induced Angina (exang)\n0: No\n"
        "Maximum Heart Rate Achieved (thalach)\n145 bpm\n"
        "ST Depression (oldpeak)\n1.2 mm\n"
        "Peak ST Segment Slope (slope)\n2: Flat\n"
        "Fluoroscopy Major Vessels (ca)\n0\n"
        "Thallium Scintigraphy (thal)\n3: Normal\n"
    )
    pdf_bytes = create_sample_pdf(text)
    response = client.post("/extract-report", data={"file": (io.BytesIO(pdf_bytes), "table.pdf")}, content_type="multipart/form-data")
    assert response.status_code == 200
    res = response.get_json()
    vals = res["extractedValues"]
    assert vals["patientName"] == "Alex Morgan"
    assert vals["age"] == 54
    assert vals["sex"] == 1
    assert vals["cp"] == 2
    assert vals["trestbps"] == 138
    assert vals["chol"] == 228
    assert vals["fbs"] == 0
    assert vals["restecg"] == 0
    assert vals["thalach"] == 145
    assert vals["exang"] == 0
    assert vals["oldpeak"] == 1.2
    assert vals["slope"] == 2
    assert vals["ca"] == "0"
    assert vals["thal"] == "3"
    assert res["missingFields"] == []




