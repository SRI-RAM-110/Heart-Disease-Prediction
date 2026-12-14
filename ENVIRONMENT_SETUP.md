# Environment Setup Guide (Local Windows Execution)

**Project:** Heart Disease Prediction  
**Academic Title:** Machine Learning-Based Prediction of Heart Disease Using Patient Health Data  

> **Scope Note:** This application is designed for **local Windows execution**. Cloud hosting, remote deployment, and Docker are **not required** for ordinary local usage. The existing trained ML model in `ml-service/models/` is retained as final (no retraining is performed).

## 1. System Prerequisites
- **Java:** JDK 21 LTS
- **Build Tool:** Apache Maven 3.9+
- **Python:** Python 3.12+
- **Database:** MongoDB 7+ (local `mongodb://localhost:27017` or MongoDB Atlas)
- **OCR (Optional for scanned PDFs/images):** Tesseract OCR (`tesseract-ocr`)

## 2. Environment Variables
Copy `.env.example` to `.env` and configure:
- `SPRING_DATA_MONGODB_URI` — MongoDB connection URI (local default: `mongodb://localhost:27017/heartrisk_db`)
- `JWT_SECRET` — **Required** in production/default profile; minimum 32 characters (256 bits)
- `JWT_EXPIRATION_MS` — Token lifetime in ms (default: `86400000` / 24h)
- `CORS_ALLOWED_ORIGINS` — Comma-separated trusted origins (e.g. `http://localhost:8080,http://127.0.0.1:8080`)
- `INIT_ADMIN_ENABLED` — Set to `true` only for one-time admin bootstrap with `ADMIN_EMAIL` and `ADMIN_PASSWORD` (>= 12 chars), then set back to `false`
- `FLASK_ML_URL` — URL of the Flask ML service (default: `http://localhost:5000`)
- `FLASK_ALLOWED_ORIGINS` — Comma-separated allowed origins for Flask CORS (default: `http://localhost:8080,http://127.0.0.1:8080,http://backend:8080`)

## 3. Model Artifacts
Authoritative serialized artifacts reside in `ml-service/models/`:
- `ml-service/models/heart_disease_model.pkl`
- `ml-service/models/feature_columns.pkl`

## 4. Running Services Locally (Recommended)
Double-click `start.bat` (or run `.\start.bat` from PowerShell/CMD). It starts:
1. Local MongoDB service (`MongoDB`)
2. Flask ML Service on port `5000`
3. Spring Boot Backend on port `8080` with `SPRING_PROFILES_ACTIVE=dev`

To stop services, run `stop.bat`.

Manual startup:
1. **Flask ML Service:**
   ```bash
   cd ml-service
   pip install -r requirements.txt
   python app.py
   ```
2. **Spring Boot Backend & Canonical Frontend (Local Dev Profile):**
   ```bash
   cd backend
   set SPRING_PROFILES_ACTIVE=dev
   mvn spring-boot:run
   ```
   Open `http://localhost:8080/` in your browser (static assets are served directly from `backend/src/main/resources/static/`).

3. **Docker Compose (Optional — Not Required for Local Use):**
   ```bash
   cd deployment
   docker compose up --build
   ```
   Ensure `SPRING_DATA_MONGODB_URI` and `JWT_SECRET` are set in your environment if using Docker Compose.
