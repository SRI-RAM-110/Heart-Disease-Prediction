# Project Cleanup Report — Heart Disease Prediction

**Project Name:** Heart Disease Prediction  
**Git Branch:** `fix/audit-and-branding`  
**Recoverable Git Checkpoint:** `backup/pre-controlled-cleanup` (at commit `18f4b6d`)  
**Git Commit/Push:** Not performed (working tree left uncommitted for user review)

---

## 1. Deleted Files and Folders

Total space recovered in this controlled cleanup: **`36,228,546` bytes (~34.55 MiB)**

| Path | Category | Size (Bytes) | Reason |
| :--- | :--- | ---: | :--- |
| `.github/modernize/java-upgrade/` (and empty `.github/modernize/`, `.github/`) | Unrelated Hooks | 1,309 | VS Code / AppMod Java upgrade extension telemetry hooks unrelated to project |
| `frontend/` (incl. duplicate static files, `vite.config.js`, `package.json`, `package-lock.json`, `node_modules/`, `dist/`) | Duplicate Frontend | 36,119,185 | Redundant copy of `backend/src/main/resources/static/` + unused Vite wrapper; Spring Boot serves the canonical frontend on `:8080` |
| `deployment/Dockerfile.frontend` | Redundant Container | 161 | Only used to build Nginx container for `frontend/` |
| `deployment/nginx.conf` | Redundant Proxy | 870 | Only used by Nginx `frontend` container |
| `ml-service/.pytest_cache/` | Python Test Cache | 1,326 | Regenerated pytest cache (note: recreated when running `pytest -v` during final verification; gitignored) |
| `ml-service/__pycache__/` | Python Bytecode Cache | 88,335 | Regenerated Python bytecode cache (note: recreated when running `pytest -v` / `app.py` during final verification; gitignored) |
| `REPOSITORY_CLEANUP_PLAN.md` | Superseded Doc | 5,236 | Consolidated into `PROJECT_CLEANUP_REPORT.md` |
| `REPOSITORY_CLEANUP_REPORT.md` | Superseded Doc | 4,880 | Consolidated into `PROJECT_CLEANUP_REPORT.md` |
| `DELETION_AND_RELOCATION_REPORT.md` | Superseded Doc | 7,244 | Pre-approval staging report consolidated into `PROJECT_CLEANUP_REPORT.md` |

---

## 2. Preserved Files and Folders

| Path / Component | Purpose | Integrity / Notes |
| :--- | :--- | :--- |
| `backend/` | Spring Boot 3.3.4 / Java 21 API & canonical static frontend | Complete application preserved (`mvn test package` passed) |
| `backend/src/main/resources/static/` | Canonical frontend (27 files: 13 HTML, 5 CSS, 9 JS) | Served directly by Spring Boot at `http://localhost:8080/` |
| `ml-service/` | Flask 3.1.3 ML Inference & Medical Report Extractor | Complete service + `test_ml_service.py` + `train_pipeline.py` preserved |
| `ml-service/models/heart_disease_model.pkl` | Authoritative Gradient Boosting model | Unchanged; SHA-256: `77f8f933fac717c1ad8b018f63e83b5712cde91de898a371644a5bde40c3b839` |
| `ml-service/models/feature_columns.pkl` | Authoritative 18-feature ordering artifact | Unchanged; SHA-256: `039f07a0c34b39afb47b6d59e5be62930a6d0b1f606122783a799333e7ec6d88` |
| `FinalResearchPaper.ipynb` | Original research Jupyter notebook | Unchanged; SHA-256: `5a49373a4029bb9462489fb96f4faa59cadcc0548401daeed8544a5e80eaaa60` |
| `Submission_Research_paper_after_modifing_paper_2.pdf` | Original peer-reviewed research paper | Unchanged; SHA-256: `eb97ffedb146fd99b552e9d17e27e5fa0a89c35b66cddc54e8f8f4f053c60efb` |
| `docs/final_documentation/` | Final Word (`.docx`) & PDF (`.pdf`) project documentation | Unchanged (`.docx` & `.pdf` verified intact) |
| `Documentation required files/` | Academic submission & reference archive (8 files) | Preserved intact |
| `deployment/Dockerfile.backend`, `deployment/Dockerfile.ml-service`, `deployment/docker-compose.yml` | Optional containerization configs | Preserved & updated for Spring Boot static serving |
| `start.bat`, `stop.bat`, `test_e2e.py`, `.env.example`, `.gitignore` | Local Windows launchers, E2E suite, config templates | Preserved |

> **Functional Internal Identifiers Preserved:** Java package `com.heartrisk`, browser storage keys (`heartrisk_token`, `heartrisk_user`, `heartrisk_current_result`), REST API routes (`/api/*`), and MongoDB database/collection names (`heartrisk_db`).

---

## 3. Modified Configuration & Documentation Files

| File | Changes Made |
| :--- | :--- |
| [deployment/docker-compose.yml](file:///c:/Users/srira/Desktop/Final_Year_Project/deployment/docker-compose.yml) | Removed `frontend` (Nginx) service; renamed containers to `heart-disease-ml-service` and `heart-disease-backend`; updated `CORS_ALLOWED_ORIGINS` to `http://localhost:8080,http://127.0.0.1:8080`; preserved `FLASK_ML_URL=http://ml-service:5000`, `SPRING_DATA_MONGODB_URI`, `JWT_SECRET`, and healthchecks |
| [.env.example](file:///c:/Users/srira/Desktop/Final_Year_Project/.env.example) | Updated `CORS_ALLOWED_ORIGINS` to `http://localhost:8080,http://127.0.0.1:8080` (removed `:5173`) |
| [ENVIRONMENT_SETUP.md](file:///c:/Users/srira/Desktop/Final_Year_Project/ENVIRONMENT_SETUP.md) | Removed Node.js/Vite build instructions; documented Spring Boot canonical static frontend on `http://localhost:8080/` |
| [README.md](file:///c:/Users/srira/Desktop/Final_Year_Project/README.md) | Updated `HeartRisk Prediction` branding to `Heart Disease Prediction`; updated directory tree to reflect `backend/src/main/resources/static/` as the canonical frontend; removed references to deleted `frontend/`, `Dockerfile.frontend`, `nginx.conf`, root `.pkl`s, and deleted audit docs; updated Section 18 Docker Compose orchestration |

---

## 4. Relocated Files

- None. All active runtime files were already in their target locations (`backend/src/main/resources/static/` and `ml-service/models/`).

---

## 5. Build and Test Results (Post-Cleanup)

| Check | Command / Target | Observed Result |
| :--- | :--- | :--- |
| **Python ML Service Tests** | `cd ml-service; pytest -v` | **PASSED** — `13 passed, 7 warnings in 7.94s` (0 failed, 0 skipped) |
| **Maven Tests & JAR Build** | `cd backend; mvn test package` | **PASSED** — `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS` in `17.416 s` (`heartrisk-backend-1.0.0.jar`) |
| **Flask Health & Model Check** | `GET http://localhost:5000/health` | **200 OK** — `status: "UP"`, `modelLoaded: true`, `featureColumnsLoaded: true`, `featureCount: 18`, `inferenceReady: true`, `modelName: "Gradient Boosting"`, `modelVersion: "1.0"`, `tesseractAvailable: false` |
| **Spring Boot Health & MongoDB** | `GET http://localhost:8080/api/health` | **200 OK** — `status: "UP"`, `springBoot: UP (3.3.4)`, `mongoDb: CONNECTED`, `flaskMlService: UP` |
| **Canonical Static Frontend Assets** | `http://localhost:8080/*` (pre-deletion parity check on `backend/src/main/resources/static/`) | **27/27 HTTP 200 OK** (0 failed) |
| **End-to-End Verification Suite** | `python test_e2e.py` (post-cleanup against live Flask + Spring Boot + MongoDB) | **43/43 PASSED (100.0%)** — Health, Static Pages, Guest Prediction & TTL, Auth/JWT, BOLA Ownership Isolation, Medical Report Upload & Extraction, Extraction-to-Prediction + PDF Download, Security/Error Handling *(Admin E2E section skipped because `E2E_ADMIN_EMAIL` / `E2E_ADMIN_PASSWORD` were not set)* |

---

## 6. Remaining Issues / Notes

1. **Docker CLI Unavailable Locally:** `docker` / `docker compose` is not installed on this Windows machine, so `docker-compose.yml` was verified by inspection/configuration review rather than `docker compose build`.
2. **Chrome DevTools Remote Debugging Unavailable:** Automated browser console inspection could not attach (`DevToolsActivePort` not enabled in Chrome), so console logs were not captured via DevTools. All 27 static assets returned HTTP 200 and `test_e2e.py` passed 43/43 checks on `http://localhost:8080/`.
3. **Optional Tesseract OCR:** `tesseractAvailable` is `false` on this Windows host (PDF/DOCX/digital text extraction works; OCR for scanned image-only reports requires installing Tesseract OCR if needed).
4. **Admin E2E Checks:** Skipped in `test_e2e.py` because `E2E_ADMIN_EMAIL` and `E2E_ADMIN_PASSWORD` environment variables were not set.
5. **Regenerated Python Caches:** Running `pytest -v` and `app.py` during verification recreated gitignored `ml-service/.pytest_cache/` and `ml-service/__pycache__/`.
