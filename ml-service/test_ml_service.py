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
    assert data["researchMetrics"]["testAccuracy"] == 0.9016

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
