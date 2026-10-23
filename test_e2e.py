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

def make_request(path, method="GET", body=None, token=None):
    url = f"{BASE_URL}{path}"
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    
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
    for page in ["/index.html", "/prediction.html", "/research.html", "/dashboard.html", "/login.html", "/register.html"]:
        status, content = make_request(page)
        assert_test(f"Frontend serves {page}", status == 200 and len(content) > 100, f"Status: {status}")

    print("\n--- 3. Guest Clinical Prediction ---")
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

    # Test /api/users/me
    status, me_res = make_request("/api/users/me", token=user_token)
    assert_test("GET /api/users/me returns profile", status == 200 and me_res.get("email") == reg_email, str(me_res))

    print("\n--- 5. Authenticated Prediction & Persistence ---")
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
        "thal": 3
    }
    status, auth_pred = make_request("/api/predictions", method="POST", body=user_patient, token=user_token)
    assert_test("Authenticated prediction returns 201/200", status in [200, 201], str(auth_pred))
    pred_id = auth_pred.get("id")
    assert_test("Authenticated prediction has persistent MongoDB ID", bool(pred_id), str(auth_pred))

    # Fetch prediction history
    status, hist = make_request("/api/predictions", token=user_token)
    assert_test("GET /api/predictions returns 200", status == 200, str(hist))
    total_count = hist.get("totalElements", hist.get("totalItems", len(hist.get("content", [])))) if isinstance(hist, dict) else 0
    assert_test("History contains saved prediction", total_count >= 1, str(hist))

    # Fetch individual prediction details
    status, detail = make_request(f"/api/predictions/{pred_id}", token=user_token)
    assert_test("GET /api/predictions/{id} returns details", status == 200 and detail.get("patientName") == "Persisted Patient Doe", str(detail))

    print("\n--- 6. PDF Report Generation ---")
    status, pdf_bytes = make_request(f"/api/predictions/{pred_id}/report", token=user_token)
    assert_test("PDF generation returns 200", status == 200, f"Status: {status}")
    assert_test("Generated file starts with %PDF magic header", isinstance(pdf_bytes, bytes) and pdf_bytes.startswith(b"%PDF"), f"Header: {pdf_bytes[:10] if isinstance(pdf_bytes, bytes) else pdf_bytes}")

    print("\n--- 7. Admin Authorization & Analytics ---")
    # Login as pre-seeded Admin
    status, admin_login = make_request("/api/auth/login", method="POST", body={"email": "admin@heartrisk.com", "password": "Admin@12345"})
    assert_test("Admin login returns 200", status == 200, str(admin_login))
    admin_token = admin_login.get("token")
    assert_test("Admin role is ROLE_ADMIN", admin_login.get("role") == "ROLE_ADMIN", str(admin_login))

    # Admin Statistics
    status, stats = make_request("/api/admin/statistics", token=admin_token)
    assert_test("Admin statistics returns 200", status == 200, str(stats))
    assert_test("Statistics contains users and predictions counts", "totalUsers" in stats and "totalPredictions" in stats, str(stats))

    # Admin Users List
    status, users_list = make_request("/api/admin/users", token=admin_token)
    assert_test("Admin users list returns 200", status == 200, str(users_list))
    assert_test("Users list contains registered users", isinstance(users_list, list) and len(users_list) >= 2, str(users_list))

    # Admin System Health
    status, adm_health = make_request("/api/admin/health", token=admin_token)
    assert_test("Admin health diagnostics returns 200", status == 200, str(adm_health))

    print("\n--- 8. Security & Isolation Checks ---")
    # Regular user attempting admin endpoint should receive 403 Forbidden
    status, forbidden_res = make_request("/api/admin/statistics", token=user_token)
    assert_test("User forbidden from admin statistics (403)", status == 403, f"Status: {status}")

    # Unauthenticated request to protected history should receive 401 Unauthorized
    status, unauth_res = make_request("/api/predictions")
    assert_test("Unauthenticated history request receives 401", status == 401, f"Status: {status}")

    # Input validation rejection: invalid age (e.g. 150) or negative chol
    bad_patient = {
        "patientName": "Invalid Patient",
        "age": 200,
        "sex": 5,
        "cp": 9,
        "trestbps": -10,
        "chol": 0,
        "fbs": 3,
        "restecg": 5,
        "thalach": 500,
        "exang": 3,
        "oldpeak": -5,
        "slope": 9,
        "ca": 10,
        "thal": 12
    }
    status, bad_res = make_request("/api/predictions", method="POST", body=bad_patient)
    assert_test("Invalid clinical inputs safely rejected (400 Bad Request)", status == 400, f"Status: {status}")

    print("\n==========================================")
    print(f"TEST RESULTS: {passed}/{total} PASSED ({(passed/total)*100:.1f}%)")
    print("==========================================\n")
    return passed == total

if __name__ == "__main__":
    success = run_tests()
    sys.exit(0 if success else 1)
