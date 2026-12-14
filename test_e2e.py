import os
import time
import sys
import json
import urllib.request
import urllib.error

BASE_URL = "http://localhost:8080"

def wait_for_spring_boot(timeout=60):
    print("Waiting for Spring Boot to be ready at http://localhost:8080/api/health...")
    start = time.time()
    while time.time() - start < timeout:
        try:
            req = urllib.request.Request(f"{BASE_URL}/api/health")
            with urllib.request.urlopen(req, timeout=3) as resp:
                if resp.status == 200:
                    data = json.loads(resp.read().decode())
                    print(f"Spring Boot is UP! Health: {data}")
                    return True
        except Exception as e:
            time.sleep(2)
    print("Timed out waiting for Spring Boot.")
    return False

def make_request(path, method="GET", body=None, token=None, guest_token=None):
    url = f"{BASE_URL}{path}"
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if guest_token:
        headers["X-Guest-Token"] = guest_token
    
    data = json.dumps(body).encode('utf-8') if body is not None else None
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            resp_bytes = resp.read()
            content_type = resp.headers.get("Content-Type", "")
            if "application/json" in content_type:
                return resp.status, json.loads(resp_bytes.decode('utf-8'))
            else:
                return resp.status, resp_bytes
    except urllib.error.HTTPError as e:
        err_bytes = e.read()
        try:
            return e.code, json.loads(err_bytes.decode('utf-8'))
        except:
            return e.code, err_bytes.decode('utf-8', errors='ignore')
    except Exception as e:
        return 0, str(e)

def make_multipart_upload(path, filename, file_bytes, content_type="application/pdf", token=None):
    boundary = "----WebKitFormBoundary" + str(int(time.time() * 1000))
    body = bytearray()
    body.extend(f"--{boundary}\r\n".encode("utf-8"))
    body.extend(f'Content-Disposition: form-data; name="file"; filename="{filename}"\r\n'.encode("utf-8"))
    body.extend(f"Content-Type: {content_type}\r\n\r\n".encode("utf-8"))
    body.extend(file_bytes)
    body.extend(f"\r\n--{boundary}--\r\n".encode("utf-8"))

    url = f"{BASE_URL}{path}"
    headers = {
        "Content-Type": f"multipart/form-data; boundary={boundary}"
    }
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, data=bytes(body), headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            resp_bytes = resp.read()
            return resp.status, json.loads(resp_bytes.decode('utf-8'))
    except urllib.error.HTTPError as e:
        err_bytes = e.read()
        try:
            return e.code, json.loads(err_bytes.decode('utf-8'))
        except:
            return e.code, err_bytes.decode('utf-8', errors='ignore')
    except Exception as e:
        return 0, str(e)

def run_tests():
    passed = 0
    total = 0

    def assert_test(name, condition, details=""):
        nonlocal passed, total
        total += 1
        if condition:
            passed += 1
            print(f" [PASS] {name}")
        else:
            print(f" [FAIL] {name}: {details}")

    if not wait_for_spring_boot():
        sys.exit(1)

    print("\n--- 1. System Health ---")
    status, health = make_request("/api/health")
    assert_test("Health Endpoint returns 200", status == 200, str(health))
    mongo_status = health.get("components", {}).get("mongoDb", {}).get("status")
    ml_status = health.get("components", {}).get("flaskMlService", {}).get("status")
    assert_test("Database status CONNECTED", mongo_status == "CONNECTED", f"Mongo status: {mongo_status}")
    assert_test("ML Service status UP", ml_status == "UP", f"ML status: {ml_status}")

    print("\n--- 2. Static Frontend Pages ---")
    for page in ["/index.html", "/prediction.html", "/report-analysis.html", "/research.html", "/dashboard.html", "/login.html", "/register.html"]:
        status, content = make_request(page)
        assert_test(f"Frontend serves {page}", status == 200 and len(content) > 100, f"Status: {status}")

    print("\n--- 3. Guest Clinical Prediction & Retention Policy ---")
    guest_payload = {
        "patientName": "Guest Patient A",
        "age": 55,
        "sex": 1,
        "cp": 3,
        "trestbps": 140,
        "chol": 260,
        "fbs": 0,
        "restecg": 0,
        "thalach": 145,
        "exang": 1,
        "oldpeak": 2.2,
        "slope": 2,
        "ca": 2,
        "thal": 7
    }
    status, pred = make_request("/api/predictions", method="POST", body=guest_payload)
    assert_test("Guest prediction returns 201/200", status in [200, 201], str(pred))
    assert_test("Guest prediction has risk result", "label" in pred and "probability" in pred, str(pred))
    assert_test("Guest prediction has Gradient Boosting model", pred.get("modelName") == "Gradient Boosting", str(pred))
    assert_test("Guest prediction has null userId and isSaved=false", pred.get("userId") is None and pred.get("isSaved") is False, str(pred))
    guest_pred_id = pred.get("id")
    guest_token = pred.get("guestAccessToken")
    assert_test("Guest prediction returns guestAccessToken", bool(guest_token), str(pred))

    # Unauthorized guest PDF request without token must be rejected
    status, _ = make_request(f"/api/predictions/{guest_pred_id}/report")
    assert_test("Guest PDF denied without X-Guest-Token (401)", status == 401, f"Status: {status}")

    # Guest can download PDF report for their temporary prediction with valid X-Guest-Token
    status, guest_pdf = make_request(f"/api/predictions/{guest_pred_id}/report", guest_token=guest_token)
    assert_test("Guest can download PDF report with X-Guest-Token", status == 200 and isinstance(guest_pdf, bytes) and guest_pdf.startswith(b"%PDF"), f"Status: {status}")

    print("\n--- 4. User Registration & Authentication ---")
    reg_email = f"tester_{int(time.time())}@heartrisk.com"
    reg_payload = {
        "name": "Clinical Test User",
        "email": reg_email,
        "password": "Password@123"
    }
    status, reg_res = make_request("/api/auth/register", method="POST", body=reg_payload)
    assert_test("Registration returns 201/200", status in [200, 201], str(reg_res))
    user_token = reg_res.get("token")
    assert_test("JWT Token received on register", bool(user_token), str(reg_res))

    # Test login
    status, login_res = make_request("/api/auth/login", method="POST", body={"email": reg_email, "password": "Password@123"})
    assert_test("Login returns 200", status == 200, str(login_res))
    assert_test("Login user role is USER", login_res.get("role") == "ROLE_USER", str(login_res))

    # Register second user (User B) for cross-user security checks
    user_b_email = f"user_b_{int(time.time())}@heartrisk.com"
    status, user_b_reg = make_request("/api/auth/register", method="POST", body={"name": "User B", "email": user_b_email, "password": "Password@123"})
    user_b_token = user_b_reg.get("token")
    assert_test("User B registered for security testing", bool(user_b_token))

    print("\n--- 5. Authenticated Prediction & Ownership Isolation (BOLA) ---")
    user_patient = {
        "patientName": "Persisted Patient Doe",
        "age": 48,
        "sex": 0,
        "cp": 1,
        "trestbps": 120,
        "chol": 210,
        "fbs": 0,
        "restecg": 1,
        "thalach": 165,
        "exang": 0,
        "oldpeak": 0.4,
        "slope": 1,
        "ca": 0,
        "thal": 3,
        "saveToHistory": True
    }
    status, auth_pred = make_request("/api/predictions", method="POST", body=user_patient, token=user_token)
    assert_test("Authenticated prediction returns 201/200", status in [200, 201], str(auth_pred))
    pred_id = auth_pred.get("id")
    assert_test("Authenticated prediction has persistent MongoDB ID", bool(pred_id), str(auth_pred))

    # Owner (User A) accesses prediction and report
    status, detail = make_request(f"/api/predictions/{pred_id}", token=user_token)
    assert_test("Owner (User A) accesses prediction", status == 200 and detail.get("patientName") == "Persisted Patient Doe", str(detail))
    status, pdf_bytes = make_request(f"/api/predictions/{pred_id}/report", token=user_token)
    assert_test("Owner (User A) downloads PDF report", status == 200 and pdf_bytes.startswith(b"%PDF"))

    # Attacker / User B attempts to access User A's prediction (BOLA check)
    status, bola_detail = make_request(f"/api/predictions/{pred_id}", token=user_b_token)
    assert_test("User B denied access to User A's prediction (401/403)", status in [401, 403], f"Status: {status}")

    # Attacker / User B attempts to download User A's PDF report
    status, bola_report = make_request(f"/api/predictions/{pred_id}/report", token=user_b_token)
    assert_test("User B denied download of User A's PDF report (401/403)", status in [401, 403], f"Status: {status}")

    # Anonymous user attempts to download registered User A's PDF report
    status, anon_report = make_request(f"/api/predictions/{pred_id}/report")
    assert_test("Anonymous user denied download of registered prediction PDF (401/403)", status in [401, 403], f"Status: {status}")

    print("\n--- 6. Medical Report Intelligence Upload & Extraction ---")
    import fitz
    doc = fitz.open()
    page = doc.new_page()
    sample_clinical_text = """
    CARDIOLOGY CLINICAL SUMMARY REPORT
    Patient: Michael Scott    Age: 59 Years    Gender: Male
    Vitals & Labs:
    Blood Pressure: 150/92 mmHg
    Total Cholesterol: 275 mg/dL
    Fasting Blood Sugar: 125 mg/dL
    Resting ECG: Normal
    Max Heart Rate achieved: 135 bpm
    Chest Pain: Atypical Angina
    Exercise Induced Angina: Yes
    ST Depression (Oldpeak): 1.8 mm
    Slope of peak exercise ST segment: Flat
    Major vessels colored by fluoroscopy: 2 vessels
    Thallium Stress Test: Reversible defect (Type 7)
    """
    page.insert_text((50, 72), sample_clinical_text)
    test_pdf_bytes = doc.tobytes()
    doc.close()

    # Upload via Spring Boot upload-report endpoint
    status, extract_res = make_multipart_upload("/api/predictions/upload-report", "michael_scott_cardio.pdf", test_pdf_bytes, token=user_token)
    assert_test("Report upload endpoint returns 200", status == 200, str(extract_res))
    assert_test("Extraction status is SUCCESS", extract_res.get("status") == "SUCCESS", str(extract_res))
    assert_test("Extraction extracted Michael Scott", extract_res.get("extractedValues", {}).get("patientName") == "Michael Scott", str(extract_res))
    assert_test("Extraction extracted age 59", extract_res.get("extractedValues", {}).get("age") == 59, str(extract_res))
    assert_test("Extraction extracted cholesterol 275", extract_res.get("extractedValues", {}).get("chol") == 275, str(extract_res))
    assert_test("Extraction marked ready for inference", extract_res.get("isReadyForInference") is True, str(extract_res))

    # Test rejection of oversized file (>12MB)
    huge_pdf = b"%PDF-1.4\n" + b"0" * (13 * 1024 * 1024)
    status, huge_res = make_multipart_upload("/api/predictions/upload-report", "huge.pdf", huge_pdf, token=user_token)
    assert_test("Oversized upload (>12MB) rejected (400 or 413)", status in [400, 413], f"Status: {status}")

    # Test rejection of unsupported file type (.exe)
    status, bad_ext_res = make_multipart_upload("/api/predictions/upload-report", "malware.exe", b"binary content", token=user_token)
    assert_test("Unsupported extension (.exe) rejected (400)", status == 400, f"Status: {status}")

    print("\n--- 7. End-to-End Extraction Review to Prediction ---")
    extracted_vals = extract_res.get("extractedValues", {})
    report_prediction_payload = {
        "patientName": extracted_vals.get("patientName"),
        "age": extracted_vals.get("age"),
        "sex": extracted_vals.get("sex"),
        "cp": extracted_vals.get("cp"),
        "trestbps": extracted_vals.get("trestbps"),
        "chol": extracted_vals.get("chol"),
        "fbs": extracted_vals.get("fbs"),
        "restecg": extracted_vals.get("restecg"),
        "thalach": extracted_vals.get("thalach"),
        "exang": extracted_vals.get("exang"),
        "oldpeak": extracted_vals.get("oldpeak"),
        "slope": extracted_vals.get("slope"),
        "ca": str(extracted_vals.get("ca")),
        "thal": str(extracted_vals.get("thal")),
        "sourceType": "MEDICAL_REPORT",
        "sourceFilename": "michael_scott_cardio.pdf",
        "extractionWarnings": "Verified and confirmed during clinical review",
        "saveToHistory": True
    }
    status, rep_pred_res = make_request("/api/predictions", method="POST", body=report_prediction_payload, token=user_token)
    assert_test("Report-based prediction returns 201/200", status in [200, 201], str(rep_pred_res))
    assert_test("Report prediction preserves sourceType MEDICAL_REPORT", rep_pred_res.get("sourceType") == "MEDICAL_REPORT", str(rep_pred_res))
    assert_test("Report prediction preserves sourceFilename", rep_pred_res.get("sourceFilename") == "michael_scott_cardio.pdf", str(rep_pred_res))

    # Verify generated PDF contains source report info
    rep_pred_id = rep_pred_res.get("id")
    status, rep_pdf = make_request(f"/api/predictions/{rep_pred_id}/report", token=user_token)
    assert_test("Report-based prediction PDF downloaded successfully", status == 200 and rep_pdf.startswith(b"%PDF"))

    print("\n--- 8. Administrator Access & Analytics ---")
    admin_email = os.getenv("E2E_ADMIN_EMAIL", "")
    admin_password = os.getenv("E2E_ADMIN_PASSWORD", "")
    if not admin_email or not admin_password:
        print(" [SKIP] Admin E2E checks skipped (set E2E_ADMIN_EMAIL and E2E_ADMIN_PASSWORD to run).")
    else:
        status, admin_login = make_request("/api/auth/login", method="POST", body={"email": admin_email, "password": admin_password})
        assert_test("Admin login returns 200", status == 200, str(admin_login))
        admin_token = admin_login.get("token")

        status, stats = make_request("/api/admin/statistics", token=admin_token)
        assert_test("Admin statistics returns 200", status == 200, str(stats))
        assert_test("Statistics contains users and predictions counts", "totalUsers" in stats and "totalPredictions" in stats, str(stats))

        # Admin can view all predictions and download User A's PDF
        status, admin_pdf = make_request(f"/api/predictions/{pred_id}/report", token=admin_token)
        assert_test("Admin authorized to download User A's PDF report", status == 200 and admin_pdf.startswith(b"%PDF"))

    print("\n--- 9. Security & Error Handling ---")
    status, forbidden_res = make_request("/api/admin/statistics", token=user_token)
    assert_test("Regular user forbidden from admin statistics (403)", status == 403, f"Status: {status}")

    status, unauth_res = make_request("/api/predictions")
    assert_test("Unauthenticated history request receives 401", status == 401, f"Status: {status}")

    print("\n==========================================")
    print(f"E2E TEST RESULTS: {passed}/{total} PASSED ({(passed/total)*100:.1f}%)")
    print("==========================================\n")
    return passed == total

if __name__ == "__main__":
    success = run_tests()
    sys.exit(0 if success else 1)

