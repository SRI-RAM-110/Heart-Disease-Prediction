# Heart Disease Prediction: Clinical Decision-Support Web Application

**Academic Project Title:** *Machine Learning-Based Prediction of Heart Disease Using Patient Health Data*

> **Local Execution & Model Policy:** This project is designed to run **locally on Windows** (`start.bat`). Hosting/deployment and Docker are optional and not required. The existing serialized ML model (`ml-service/models/heart_disease_model.pkl`) is retained as final without retraining (Tuned 5-fold CV accuracy: **80.11%**; Untuned baseline held-out accuracy: **90.16%**; Tuned held-out test accuracy: **Not independently established**).

[![Java](https://img.shields.io/badge/Java-21_LTS-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.4-6DB33F?style=for-the-badge&logo=spring-boot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Python](https://img.shields.io/badge/Python-3.12-3776AB?style=for-the-badge&logo=python&logoColor=white)](https://www.python.org/)
[![Flask](https://img.shields.io/badge/Flask-3.1.3-000000?style=for-the-badge&logo=flask&logoColor=white)](https://flask.palletsprojects.com/)
[![MongoDB](https://img.shields.io/badge/MongoDB-Atlas_Ready-47A248?style=for-the-badge&logo=mongodb&logoColor=white)](https://www.mongodb.com/)
[![Bootstrap](https://img.shields.io/badge/Bootstrap-5.3-7952B3?style=for-the-badge&logo=bootstrap&logoColor=white)](https://getbootstrap.com/)
[![Docker](https://img.shields.io/badge/Docker-Ready-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)

An end-to-end, production-quality, clinical decision-support web application that operationalizes a pre-trained **Gradient Boosting Machine Learning model** for early coronary artery disease prediction, built from peer-reviewed clinical research and Cleveland Heart Disease experimental data. Now enhanced with an intelligent, multi-format **Medical Report Analysis & Extraction** engine.

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Problem Statement](#2-problem-statement)
3. [Research Basis & Theoretical Foundation](#3-research-basis--theoretical-foundation)
4. [Key Features](#4-key-features)
5. [High-Level System Architecture](#5-high-level-system-architecture)
6. [Technology Stack](#6-technology-stack)
7. [Directory Structure](#7-directory-structure)
8. [Machine Learning Model Information](#8-machine-learning-model-information)
9. [How the Model is Loaded & Verified](#9-how-the-model-is-loaded--verified)
10. [Medical Report Analysis & Document Extraction](#10-medical-report-analysis--document-extraction)
11. [Database Setup & Schema Design](#11-database-setup--schema-design)
12. [MongoDB Atlas Configuration](#12-mongodb-atlas-configuration)
13. [Environment Variables](#13-environment-variables)
14. [Backend Setup (Spring Boot)](#14-backend-setup-spring-boot)
15. [ML Service Setup (Flask) & OCR Configuration](#15-ml-service-setup-flask--ocr-configuration)
16. [Frontend Architecture](#16-frontend-architecture)
17. [Running Locally Step-by-Step](#17-running-locally-step-by-step)
18. [Running with Docker Compose](#18-running-with-docker-compose)
19. [REST API Documentation](#19-rest-api-documentation)
20. [Testing & Quality Assurance](#20-testing--quality-assurance)
21. [Production Deployment Guidelines](#21-production-deployment-guidelines)
22. [Troubleshooting & Diagnostics](#22-troubleshooting--diagnostics)
23. [Security Architecture](#23-security-architecture)
24. [Research Limitations & Boundary Conditions](#24-research-limitations--boundary-conditions)
25. [Medical Disclaimer](#25-medical-disclaimer)
26. [Viva & Project Evaluation Defense Guide](#26-viva--project-evaluation-defense-guide)

---

## 1. Project Overview

**Heart Disease Prediction** is a final-year software engineering and machine learning deployment project designed to bridge the critical gap between academic ML research and clinical decision support.

Rather than remaining an isolated Jupyter Notebook, the trained machine learning pipeline is architected into an enterprise full-stack system comprising:
- A dedicated **Python Flask ML Microservice** encapsulating the authoritative serialized Gradient Boosting model artifact (`heart_disease_model.pkl`), exact feature pipeline (`feature_columns.pkl`), and multi-format medical document extraction engine (`extractor.py`).
- An enterprise **Java 21 / Spring Boot 3** application gateway providing stateless JWT authentication, role-based access control (RBAC), multi-tenant ownership enforcement, multipart report proxying, input validation, clinical PDF report compilation, and MongoDB Atlas persistence.
- A modern medical **HTML5 / CSS3 / Vanilla JavaScript / Bootstrap 5** user interface delivering an accessible patient prediction workflow, dedicated medical report upload & interactive review workspace (`/report-analysis.html`), risk gauges, model-level explainability, research telemetry, and administration portal.

---

## 2. Problem Statement

Cardiovascular diseases (CVDs) are the leading cause of global mortality, accounting for an estimated 17.9 million deaths annually. Early identification of symptomatic and asymptomatic patients at risk of coronary artery disease enables preventative lifestyle and pharmacological interventions. 

While clinical research frequently publishes high-accuracy predictive models, real-world adoption is limited because:
1. Academic models lack robust, scalable, and secure application programming interfaces (APIs).
2. Clinicians and patients are forced to manually locate, translate, and enter complex lab parameters from dense medical reports into raw dataset inputs (e.g., `cp`, `trestbps`, `thalach`).
3. Prediction outputs are often presented as "black boxes" lacking model-level feature importance or transparent experimental baselines.
4. Security, audit logging, BOLA/IDOR protection, and downloadable diagnostic summaries are frequently omitted.

**Heart Disease Prediction** solves these challenges by packaging the research into a trustworthy, responsive, and verifiable clinical decision-support ecosystem.

---

## 3. Research Basis & Theoretical Foundation

The application is grounded in the accompanying research paper:
> **Research Title:** *Early Detection of Heart Disease Using Supervised Machine Learning Classifiers*  
> **Source Documents:** `Submission_Research_paper_after_modifing_paper_2.pdf` and `FinalResearchPaper.ipynb`  
> **Benchmark Dataset:** Cleveland Heart Disease Database (UCI Machine Learning Repository, 303 patient records, 14 clinical attributes).

### Benchmark Comparison from Research Paper
The research evaluated six supervised machine learning algorithms under identical experimental conditions:

| Algorithm | Paper Accuracy | Verified Notebook Accuracy | Status in Production |
|---|---|---|---|
| **Gradient Boosting (Untuned Baseline)** | **90.16%** | **90.16%** (Cell 26) | Baseline Reference |
| **Gradient Boosting (GridSearchCV Tuned)** | — | **80.11%** (5-fold CV) | **Deployed Production Artifact (`max_depth=2, n_estimators=50`)** |
| Random Forest | 88.52% | 88.52% | Comparative Baseline |
| Logistic Regression | 86.88% | 86.88% | Comparative Baseline |
| Decision Tree | 73.77% | 73.77% | Comparative Baseline |
| K-Nearest Neighbors (KNN) | 73.77% | 73.77% | Comparative Baseline |
| Naive Bayes | 68.85% | 68.85% | Comparative Baseline |

Detailed mathematical comparisons, confusion matrices, and ROC-AUC curves are accessible on the in-app **Research & Model Analysis** page (`/research.html`) and documented in [Heart_Disease_Prediction_Project_Documentation.pdf](file:///c:/Users/srira/Desktop/Final_Year_Project/docs/final_documentation/Heart_Disease_Prediction_Project_Documentation.pdf).

---

## 4. Key Features

### For Patients and Guests (Unauthenticated)
- **Medical Report Intelligence:** Direct upload of patient laboratory test results and discharge summaries (PDF, DOCX, DOC, JPG, PNG up to 12 MB) with automated clinical entity extraction and unit conversion.
- **Human-in-the-Loop Review:** Interactive, editable review workspace displaying extracted values, confidence indicators, and missing field alerts prior to inference.
- **Guest Risk Prediction:** Instant calculation of cardiovascular risk with 24-hour TTL automatic cleanup for data privacy.
- **Human-Readable Clinical Fields:** Clear terminology (e.g., *"Chest Pain Type"*, *"ST Depression"*, *"Thallium Stress Scintigraphy"*) with informative tooltips.
- **Instant Clinical Result:** Risk badge (High Risk / Low Risk), calibrated probability percentage, model attribution, and top contributing model features.
- **Downloadable PDF Report:** Formal clinical summary generated instantly via OpenPDF with a mandatory medical disclaimer and source document attribution.
- **Interactive Research Hub:** Transparent access to dataset distributions, 6-classifier benchmarking, confusion matrix, and ROC-AUC curves.

### For Registered Users (Authenticated)
- **User Dashboard:** Real-time statistics of patient tests performed, disease vs. normal breakdown, and quick-action shortcuts.
- **Persistent Clinical History:** Searchable, filterable (by risk level), and sortable table of all past patient predictions.
- **BOLA/IDOR Protection:** Strict multi-tenant data boundaries ensuring User A cannot access or download User B's prediction details or PDF reports.
- **Profile Management:** View registered credentials and manage account information.

### For System Administrators
- **Administrative Command Center:** Live dashboard displaying system-wide user totals, aggregate prediction telemetry, and risk ratios.
- **User Management Portal:** Full audit view of registered clinical users with registration timestamps and assigned roles.
- **Prediction Audit Log:** Consolidated administrative oversight of all clinical predictions across the organization.
- **Real-Time Health Diagnostics:** Multi-component status monitoring showing live connectivity to Spring Boot, MongoDB Atlas, and Flask ML Microservice (including OCR readiness).

---

## 5. High-Level System Architecture

```
                                USER BROWSER
                         (HTML5 / CSS3 / JS / Bootstrap 5)
                                     |
                                     | REST API + JWT / Multipart Upload (Port 8080)
                                     v
                       +---------------------------+
                       |    SPRING BOOT BACKEND    |
                       |       (Java 21 LTS)       |
                       +-------------+-------------+
                                     |
                 +-------------------+-------------------+
                 |                                       |
                 v (Internal HTTP /port 5000)            v (MongoDB Protocol /port 27017)
      +---------------------+                 +---------------------+
      |   FLASK ML SERVICE  |                 |    MONGODB ATLAS    |
      |    (Python 3.12)    |                 |   (Cloud Database)  |
      +----------+----------+                 +---------------------+
                 |
                 +--> [ Document Extractor (extractor.py) ]
                 |    (PyMuPDF / python-docx / Pillow / Tesseract OCR)
                 |
                 +--> Exact Feature Vector (18 Features)
                 v
   +----------------------------+
   |   AUTHORITATIVE ARTIFACTS  |
   | - heart_disease_model.pkl  |
   | - feature_columns.pkl      |
   +----------------------------+
```

### Critical Architectural Boundaries
1. **Strict Client-Server Decoupling:** The browser communicates **exclusively** with Spring Boot. The browser never makes direct network requests to Flask or MongoDB.
2. **Ephemeral Document Processing:** Medical reports are streamed into memory/temp buffers, processed, and unlinked immediately. No patient medical documents are stored on the server filesystem.
3. **Deterministic Feature Ordering:** Flask verifies that the input vector strictly follows the 18 columns dictated by `feature_columns.pkl` before passing data to `heart_disease_model.pkl`.
4. **Defense-in-Depth Validation:** Data validity is verified at three distinct layers:
   - Browser client (HTML5 constraints, file size pre-check, and JS regex/bounds checking).
   - Spring Boot application layer (Jakarta Bean Validation annotations and multipart size limiting).
   - Flask ML inference layer (Python type coercion, categorical domain validation, and null safety).

---

## 6. Technology Stack

### Frontend
- **Markup & Structure:** HTML5 (Semantic elements, ARIA accessibility attributes)
- **Styling:** CSS3 (Modern Medical design token system, CSS custom properties, responsive grid, zero inline CSS)
- **CSS Framework:** Bootstrap 5.3.3 (Responsive layout grid, modals, navbar components)
- **Client Logic:** Vanilla JavaScript ES6+ (Modular architecture, Fetch API wrapper, JWT storage, HTML Canvas chart rendering)
- **Iconography:** Bootstrap Icons 1.11.3

### Backend Application
- **Runtime:** Java 21 LTS (OpenJDK / Eclipse Temurin)
- **Framework:** Spring Boot 3.3.4
- **Web Layer:** Spring MVC (RESTful endpoints, asynchronous error handling)
- **Security:** Spring Security 6 (Stateless JWT token authentication, BCrypt password hashing, ownership authorization)
- **Data Access:** Spring Data MongoDB (Repository abstractions, TTL index auto-cleanup, compound indexes)
- **PDF Engine:** OpenPDF 2.0.3 (Vector clinical document generation)
- **Utilities:** Project Lombok, Jakarta Bean Validation

### Machine Learning Inference & Extraction Service
- **Runtime:** Python 3.12
- **Web Micro-Framework:** Flask 3.1.3 + Gunicorn / Waitress
- **ML Runtime:** scikit-learn 1.6.1
- **Serialization:** joblib 1.5.3
- **Data Manipulation:** pandas 2.2.3, numpy 2.2.3
- **Document Text Extraction:** PyMuPDF (`fitz`) 1.25.3, `python-docx` 1.1.2, `pypdf` 5.3.1
- **OCR Engine:** Pillow (`PIL`) 11.1.0, `pytesseract` 0.3.13, Tesseract OCR Engine

### Database
- **Database Engine:** MongoDB Atlas (Cloud) / MongoDB 7.0+ (Local fallback)
- **Collections:** `users`, `predictions` (with 24-hour TTL index for guest records)

---

## 7. Directory Structure

```
Final_Year_Project/
├── backend/                              # Spring Boot Application Root
│   ├── src/main/java/com/heartrisk/
│   │   ├── config/                       # Security, MVC, MongoDB configurations
│   │   ├── controller/                   # REST API Controllers (Auth, Prediction, User, Admin, Health)
│   │   ├── dto/                          # Request & Response DTOs (including ReportExtractionResponse)
│   │   ├── entity/                       # MongoDB Document Entities (User, Prediction, ClinicalInputs)
│   │   ├── exception/                    # Global Exception Handler & RFC-7807 Error Responses
│   │   ├── repository/                   # Spring Data MongoDB Repositories
│   │   ├── security/                     # JWT Filter, Token Provider, UserDetailsService
│   │   ├── service/                      # Business Services (Auth, Prediction, Flask Client, PDF, Admin)
│   │   ├── util/                         # Security & Clinical Utilities
│   │   └── HeartRiskApplication.java     # Spring Boot Main Entry Point
│   ├── src/main/resources/
│   │   ├── application.yml               # Application configuration & env bindings (12MB upload limit)
│   │   ├── application-dev.yml           # Local Windows development profile
│   │   └── static/                       # Canonical Modern Medical Web Client (served by Spring Boot on :8080)
│   │       ├── index.html                # Landing page & Clinical Overview
│   │       ├── login.html                # Secure Sign In
│   │       ├── register.html             # Clinician / User Account Registration
│   │       ├── prediction.html           # Patient Clinical Form with Pre-Submission Review Modal
│   │       ├── report-analysis.html      # Medical Report Upload & Clinical Review Workspace
│   │       ├── result.html               # Clinical Outcome Showcase, Gauge & Feature Importance
│   │       ├── research.html             # Research & Model Analysis (6-Model Comparison, ROC, CM)
│   │       ├── dashboard.html            # Authenticated User Dashboard
│   │       ├── history.html              # Clinical History with Search, Filter & Pagination
│   │       ├── profile.html              # User Profile & Account Settings
│   │       ├── admin/                    # Administrator Module (dashboard, users, predictions)
│   │       ├── css/                      # Modular External CSS (No inline styles)
│   │       └── js/                       # Modular JavaScript Architecture
│   └── pom.xml                           # Maven dependencies & build lifecycle
│
├── ml-service/                           # Flask ML Inference & Extraction Microservice
│   ├── models/
│   │   ├── heart_disease_model.pkl       # Authoritative Gradient Boosting Model Artifact
│   │   └── feature_columns.pkl           # Authoritative 18-Feature Sequence Artifact
│   ├── app.py                            # Flask Service, Verification, Inference & Extraction API
│   ├── extractor.py                      # Multi-Format Text Extraction & Clinical NLP Normalizer
│   ├── test_ml_service.py                # 13-Test Pytest Suite (Extraction + ML Inference)
│   └── requirements.txt                  # Python runtime dependencies
│
├── deployment/                           # Containerization Configuration (Optional)
│   ├── Dockerfile.backend                # Multi-stage Java 21 Spring Boot + Static Frontend Container
│   ├── Dockerfile.ml-service             # Python 3.12-slim Flask Container
│   └── docker-compose.yml                # Multi-Service Orchestration (ml-service + backend)
│
├── docs/final_documentation/             # Final Academic Project Report (.docx & .pdf)
├── Documentation required files/         # Academic Submission & Reference Archive
├── FinalResearchPaper.ipynb              # Original Research Jupyter Notebook (preserved)
├── Submission_Research_paper_...pdf      # Original Peer-Reviewed Research Paper (preserved)
├── test_e2e.py                           # Automated End-to-End Suite
├── PROJECT_CLEANUP_REPORT.md             # Controlled Workspace Cleanup & Verification Record
├── MODEL_VALIDATION.md                   # Comprehensive Model Validation & Discrepancy Analysis
├── MEDICAL_REPORT_FEATURE.md             # Complete Medical Report Feature Architecture & Specifications
├── .env.example                          # Template for environment configuration
├── .gitignore                            # Exclusions for secrets, builds, and logs
└── README.md                             # Authoritative Project Documentation
```

---

## 8. Machine Learning Model Information

| Attribute | Value |
|---|---|
| **Algorithm** | Gradient Boosting Classifier (`sklearn.ensemble.GradientBoostingClassifier`) |
| **Hyperparameters** | `learning_rate=0.1`, `max_depth=2`, `n_estimators=50`, `random_state=42`, `loss='log_loss'` |
| **Optimization Method** | `GridSearchCV` (Notebook Cells 29–30) |
| **Input Shape** | Exactly 18 numerical features (1D vector of shape `(1, 18)`) |
| **Target Variable** | Binary: `0` (No Heart Disease / Low Risk), `1` (Heart Disease Detected / High Risk) |
| **Calibration Method** | Platt Scaling / Sigmoid probability via `predict_proba` |
| **Paper Reported Accuracy** | 90.16% |
| **Notebook Best CV Score** | 86.88% (Test Set Accuracy), 84.71% (Mean 5-Fold Cross-Validation) |

### Input Features & Transformation Pipeline

The original 13 Cleveland clinical attributes were transformed into 18 columns via one-hot encoding on nominal features:

1. `age`: Patient age in years (Range: 18–100)
2. `sex`: Biological sex (1 = Male, 0 = Female)
3. `cp`: Chest pain type (0 = Typical Angina, 1 = Atypical Angina, 2 = Non-Anginal, 3 = Asymptomatic)
4. `trestbps`: Resting blood pressure in mm Hg upon admission (Range: 80–220)
5. `chol`: Serum cholesterol in mg/dl (Range: 100–600)
6. `fbs`: Fasting blood sugar > 120 mg/dl (1 = True, 0 = False)
7. `restecg`: Resting ECG results (0 = Normal, 1 = ST-T Wave Abnormality, 2 = Left Ventricular Hypertrophy)
8. `thalach`: Maximum heart rate achieved during stress test (Range: 60–220 bpm)
9. `exang`: Exercise-induced angina (1 = Yes, 0 = No)
10. `oldpeak`: ST depression induced by exercise relative to rest (Range: 0.0–6.2 mm)
11. `slope`: Slope of peak exercise ST segment (0 = Upsloping, 1 = Flat, 2 = Downsloping)
12. `ca_1`: 1 major vessel colored by fluoroscopy (1 or 0)
13. `ca_2`: 2 major vessels colored by fluoroscopy (1 or 0)
14. `ca_3`: 3 major vessels colored by fluoroscopy (1 or 0)
15. `ca_?`: Unknown/unrecorded fluoroscopy vessels (1 or 0)
16. `thal_6`: Thallium stress defect: Fixed defect (1 or 0)
17. `thal_7`: Thallium stress defect: Reversible defect (1 or 0)
18. `thal_?`: Unknown/unrecorded thallium defect (1 or 0)

*Note: Baseline categories `ca=0` and `thal=3` (Normal) were dropped during training (`drop_first=True`) and are automatically represented when dummy variables are all 0.*

---

## 9. How the Model is Loaded & Verified

Flask enforces strict startup verification in `load_and_verify_artifacts()` inside `ml-service/app.py`:

```python
# 1. Existence Check
if not os.path.exists(MODEL_PATH) or not os.path.exists(FEATURE_COLUMNS_PATH):
    raise FileNotFoundError("Authoritative model artifacts are missing!")

# 2. Deserialization Check
model = joblib.load(MODEL_PATH)
feature_columns = joblib.load(FEATURE_COLUMNS_PATH)

# 3. Shape & Capability Check
assert isinstance(feature_columns, list)
assert len(feature_columns) == 18
assert hasattr(model, "predict") and hasattr(model, "predict_proba")

# 4. Synthetic Smoke Test
dummy_df = pd.DataFrame([np.zeros(18)], columns=feature_columns)
test_pred = model.predict(dummy_df)
test_prob = model.predict_proba(dummy_df)
inference_ready = True
```

If any check fails, Flask reports `inferenceReady: false` on `GET /health`, preventing silent runtime prediction failures.

---

## 10. Medical Report Analysis & Document Extraction

The dedicated **Medical Report Analysis** module allows users to upload clinical documents directly:

### 10.1 Workflow
1. **Upload:** User drags-and-drops or browses a medical document (`.pdf`, `.docx`, `.doc`, `.jpg`, `.jpeg`, `.png`, max 12 MB) on `/report-analysis.html`.
2. **Extraction:**
   - Spring Boot receives multipart file and forwards it to Flask `POST /extract-report`.
   - Flask validates magic bytes, reads text via PyMuPDF (digital PDFs) or python-docx (DOCX) or Tesseract OCR (images / scanned PDFs).
   - Clinical NLP regex extracts and normalizes the 13 Cleveland clinical features, handling units (e.g. converting `mmol/L` cholesterol to `mg/dL`).
3. **Interactive Review:**
   - The user is presented with extracted clinical values categorized with badges: `EXTRACTED` (green), `MANUAL_REVIEW` (yellow), and `MISSING` (red).
   - The user reviews, edits, and supplies any missing fields directly in the form.
4. **Clinical Confirmation:**
   - The user clicks **"Proceed to Prediction"**, opening a confirmation modal summarizing all final parameters.
5. **Inference & Attribution:**
   - Prediction is submitted with `sourceType="MEDICAL_REPORT"` and `reportFileName`.
   - Result page displays the Medical Report source badge and clinical feature importance.
   - The downloaded PDF report records the source filename and details.

Detailed clinical regexes, conversion factors, and specifications are documented in [MEDICAL_REPORT_FEATURE.md](file:///c:/Users/srira/Desktop/Final_Year_Project/MEDICAL_REPORT_FEATURE.md).

---

## 11. Database Setup & Schema Design

The application uses MongoDB for flexible, high-performance document storage.

### Collection: `users`
```json
{
  "_id": "ObjectId('6aa019678608b275184b1d2c')",
  "name": "Dr. Eleanor Vance",
  "email": "doctor@hospital.org",
  "passwordHash": "$2a$10$w81V... (BCrypt hash)",
  "role": "ROLE_USER",
  "createdAt": "2026-09-08T14:15:00.000Z",
  "updatedAt": "2026-09-08T14:15:00.000Z"
}
```
- **Indexes:** Unique index on `email`.

### Collection: `predictions`
```json
{
  "_id": "ObjectId('6aa01d7fd2fe4756d5a49fd6')",
  "userId": "6aa019678608b275184b1d2c",
  "patientName": "Robert Martinez",
  "clinicalInputs": {
    "age": 58,
    "sex": 1,
    "cp": 3,
    "trestbps": 150,
    "chol": 270,
    "fbs": 1,
    "restecg": 2,
    "thalach": 120,
    "exang": 1,
    "oldpeak": 2.6,
    "slope": 2,
    "ca": "2",
    "thal": "7"
  },
  "prediction": 1,
  "probability": 0.8924,
  "label": "Heart Disease Detected",
  "riskLevel": "High Risk",
  "modelName": "Gradient Boosting",
  "modelVersion": "1.0",
  "sourceType": "MEDICAL_REPORT",
  "reportFileName": "patient_cardiac_workup.pdf",
  "extractedFields": { "chol": "EXTRACTED", "trestbps": "EXTRACTED", "thalach": "EXTRACTED" },
  "isSaved": true,
  "expiresAt": null,
  "createdAt": "2026-09-08T14:36:47.228Z",
  "updatedAt": "2026-09-08T14:36:47.228Z"
}
```
- **Indexes:**
  - Compound index on `{ "userId": 1, "createdAt": -1 }`.
  - Index on `{ "riskLevel": 1 }`.
  - **TTL Index:** `{ "expiresAt": 1 }` with `expireAfterSeconds: 0`. For guest predictions, `expiresAt` is set to `createdAt + 24h` for automatic MongoDB purge. For authenticated users, `expiresAt` is `null` (preserved permanently).

---

## 12. MongoDB Atlas Configuration

To connect the application to your MongoDB Atlas cluster:

1. Log into your [MongoDB Atlas Console](https://cloud.mongodb.com/).
2. Under **Database Access**, create a user with `Read and Write to any database` privileges.
3. Under **Network Access**, add your current IP address (or `0.0.0.0/0` for cloud deployment).
4. Go to **Clusters** -> **Connect** -> **Drivers** -> Select **Java** (or standard connection string).
5. Copy your connection string:
   ```
   mongodb+srv://<username>:<password>@cluster0.abcde.mongodb.net/heartrisk_db?retryWrites=true&w=majority
   ```
6. Set the `SPRING_DATA_MONGODB_URI` environment variable (in `.env` or system environment):
   ```bash
   export SPRING_DATA_MONGODB_URI="mongodb+srv://admin:MySecurePass123@cluster0.abcde.mongodb.net/heartrisk_db?retryWrites=true&w=majority"
   ```

When running locally without Atlas, Spring Boot automatically connects to `mongodb://localhost:27017/heartrisk_db`.

---

## 13. Environment Variables

Create a `.env` file in the root directory by copying `.env.example`:

```bash
cp .env.example .env
```

| Variable | Default Value | Description |
|---|---|---|
| `SERVER_PORT` | `8080` | Port for Spring Boot application |
| `SPRING_DATA_MONGODB_URI` | `mongodb://localhost:27017/heartrisk_db` | MongoDB Atlas / local connection URI |
| `JWT_SECRET` | *(256-bit Hex Key)* | 256-bit cryptographically secure key for signing JWTs |
| `JWT_EXPIRATION_MS` | `86400000` | JWT token validity in milliseconds (24 hours) |
| `FLASK_ML_URL` | `http://localhost:5000` | Internal URL where Flask ML service listens |
| `FLASK_PORT` | `5000` | Port for Flask ML microservice |
| `MODEL_PATH` | `models/heart_disease_model.pkl` | Path to serialized Gradient Boosting model |
| `FEATURE_COLUMNS_PATH` | `models/feature_columns.pkl` | Path to serialized feature columns list |
| `MODEL_NAME` | `Gradient Boosting` | Model display name |
| `MODEL_VERSION` | `1.0` | Application model version string |

---

## 14. Backend Setup (Spring Boot)

### Prerequisites
- Java Development Kit (JDK) 21 LTS installed (`java -version`)
- Apache Maven 3.9+ installed (`mvn -v`)

### Build & Package
```bash
cd backend
mvn clean package -DskipTests
```

### Run Tests
```bash
mvn test
```
*(Executes all Spring Boot integration and unit tests, including PDF generation, security authorization, and report extraction validation).*

### Run Application Locally
```bash
mvn spring-boot:run
```
The Spring Boot backend will start on `http://localhost:8080`.

---

## 15. ML Service Setup (Flask) & OCR Configuration

### Prerequisites
- Python 3.12+ installed
- `pip` package manager installed

### Tesseract OCR Installation (Optional, for scanned PDFs & images)
The service natively processes digital PDFs and Word documents (`.docx`) without Tesseract. To enable OCR for scanned images and paper documents:
- **Windows:** Download and run the installer from [UB-Mannheim Tesseract](https://github.com/UB-Mannheim/tesseract/wiki). Ensure installation path (`C:\Program Files\Tesseract-OCR`) is added to system `PATH`.
- **Linux (Debian/Ubuntu):**
  ```bash
  sudo apt-get update && sudo apt-get install -y tesseract-ocr
  ```
- **macOS:**
  ```bash
  brew install tesseract
  ```

### Installation & Execution
```bash
cd ml-service
python -m venv venv
# On Windows:
venv\Scripts\activate
# On Linux/macOS:
source venv/bin/activate

pip install -r requirements.txt
python app.py
```

### Run ML Unit Tests
```bash
pytest test_ml_service.py -v
```
*(Executes all 13 ML unit tests including PDF text extraction, DOCX extraction, unit normalization, oversized file rejection, corrupted file handling, and model inference).*

The Flask ML service will start on `http://localhost:5000`.

---

## 16. Frontend Architecture

The frontend is implemented entirely using **standard modern web technologies** without complex frontend framework overhead.

### Design System: "Modern Medical"
- **Color Tokens:** Deep Navy (`#1a365d`), Vibrant Teal (`#0d9488`), Soft Diagnostic Slate (`#f8fafc`), Clean Borders (`#e2e8f0`).
- **Typography:** Inter (`font-family: 'Inter', sans-serif`).
- **Accessibility:** ARIA labels, semantic HTML5, focus outlines, high-contrast badges, keyboard navigation.
- **Modular External CSS:** Primary layout and component styles reside in modular stylesheets (`style.css`, `prediction.css`, `report.css`, `auth.css`, `dashboard.css`).
- **Interactive Visualizations:** Pure HTML5 Canvas charts in `research.js` and pure SVG animated gauge meters on `result.html`.

---

## 17. Running Locally Step-by-Step

### Step 1: Start MongoDB
```bash
# Windows:
net start MongoDB
# Linux:
sudo systemctl start mongod
# macOS:
brew services start mongodb-community
```

### Step 2: Start Flask ML Inference Service
```bash
cd ml-service
python app.py
```
*Verify ready: `curl http://localhost:5000/health`*

### Step 3: Start Spring Boot Application Gateway
```bash
cd backend
mvn spring-boot:run
```
*Verify ready: `curl http://localhost:8080/api/health`*

### Step 4: Open the Application
Navigate to:
```
http://localhost:8080/
```
Or explore the Medical Report feature directly at:
```
http://localhost:8080/report-analysis.html
```

---

## 18. Running with Docker Compose

For containerized deployment, execute from the project root:

```bash
docker-compose -f deployment/docker-compose.yml up --build -d
```

### Docker Services Orchestration
1. **`ml-service`**: Python 3.12 container exposing port 5000 with preloaded model artifacts and document extraction libraries.
2. **`backend`**: Multi-stage Eclipse Temurin Java 21 container compiling and executing the Spring Boot JAR on port 8080, serving both `/api/*` and the canonical static frontend (`src/main/resources/static/`), and connecting to MongoDB via `SPRING_DATA_MONGODB_URI`.

To check service logs:
```bash
docker-compose -f deployment/docker-compose.yml logs -f
```

To shut down containers:
```bash
docker-compose -f deployment/docker-compose.yml down
```

---

## 19. REST API Documentation

### Public Endpoints
| Method | Endpoint | Description | Request Body |
|---|---|---|---|
| `GET` | `/api/health` | Multi-component system health status | None |
| `POST` | `/api/auth/register` | Register a new user | `{"name": "...", "email": "...", "password": "..."}` |
| `POST` | `/api/auth/login` | Authenticate and obtain JWT | `{"email": "...", "password": "..."}` |
| `POST` | `/api/predictions` | Submit clinical inputs for ML prediction | `{"patientName": "...", "age": 55, ...}` |
| `POST` | `/api/predictions/upload-report` | Upload medical document for clinical entity extraction | `multipart/form-data` with `file` (max 12MB) |
| `GET` | `/api/predictions/{id}/report` | Download clinical PDF report (ownership verified) | None |

### Authenticated User Endpoints (`Authorization: Bearer <JWT>`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/users/me` | Fetch currently logged-in user profile |
| `PUT` | `/api/users/me` | Update current user profile name/email |
| `GET` | `/api/predictions` | Get paginated prediction history (`?search=&riskLevel=&page=&size=`) |
| `GET` | `/api/predictions/{id}` | Get full prediction details by ID (ownership verified) |
| `DELETE` | `/api/predictions/{id}` | Delete a prediction record from history |

### Administrator Endpoints (`Role: ROLE_ADMIN`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/admin/statistics` | Aggregate telemetry: total users, predictions, risk distribution |
| `GET` | `/api/admin/users` | List all registered users |
| `GET` | `/api/admin/predictions` | Global audit log of all predictions |
| `GET` | `/api/admin/health` | Deep component connectivity diagnostics (including OCR availability) |

---

## 20. Testing & Quality Assurance

The application features comprehensive automated test coverage across all architectural layers:

1. **Flask ML Microservice & Extraction Unit Tests (`pytest ml-service/test_ml_service.py -v`):**
   - Startup health checks & metadata verification.
   - Text extraction from digital PDF documents.
   - Clinical entity extraction from Word (`.docx`) documents.
   - Unit conversion validation (e.g. `mmol/L` cholesterol to `mg/dL`).
   - Missing clinical fields and manual review tracking.
   - Corrupted file rejection & error reporting.
   - 12 MB oversized document rejection.
   - Unsupported file format rejection (`.exe`, `.bin`).
   - Standard clinical inference and probability thresholding.
   - **Result: 13/13 PASSED (100%)**

2. **Spring Boot Integration & Unit Tests (`cd backend && mvn test`):**
   - Spring application context loading.
   - Repository persistence and query methods.
   - PDF binary generation with magic bytes `%PDF`.
   - Security authorization & ownership isolation.
   - Medical report multipart upload & extraction proxy tests.
   - **Result: 6/6 Tests PASSED (100%)**

3. **End-to-End System Suite (`python test_e2e.py`):**
   - System health & static frontend delivery.
   - Guest prediction with 24-hour TTL expiration.
   - User registration and JWT issuance.
   - Multi-tenant BOLA/IDOR isolation (User A cannot access User B's prediction).
   - Unauthorized PDF report download prevention.
   - Medical report multipart upload and clinical extraction.
   - 12 MB oversized file rejection (HTTP 413).
   - Unsupported file type rejection (HTTP 400).
   - End-to-end medical report prediction flow with attribution.
   - Admin authentication, statistics, user management, and health telemetry.
   - Role-based 403 Forbidden enforcement.
   - **Result: 45/45 PASSED (100.0%)**

---

## 21. Production Deployment Guidelines

1. **Database:** Deploy a Managed MongoDB Atlas M0 (Free Tier) or M10 cluster. Set `SPRING_DATA_MONGODB_URI`.
2. **ML Inference:** Deploy `ml-service` to an internal private container service (e.g. AWS ECS, Render Private Service). Set `FLASK_PORT=5000`.
3. **Application Gateway:** Deploy `backend` to an internet-facing container or PaaS. Set `FLASK_ML_URL` to the internal address of the ML service.
4. **Environment Security:** Inject production `JWT_SECRET` (generate with `openssl rand -hex 32`).

---

## 22. Troubleshooting & Diagnostics

| Issue | Root Cause | Solution |
|---|---|---|
| **Spring Boot fails on startup: MongoSocketOpenException** | MongoDB is not running or network connection failed | Verify local MongoDB service with `netstat -ano \| findstr :27017` or test MongoDB Atlas connection string. |
| **Prediction returns: "The prediction service is temporarily unavailable"** | Flask service is down or unreachable on port 5000 | Check if Flask is running via `curl http://localhost:5000/health`. Verify `FLASK_ML_URL` in `application.yml`. |
| **scikit-learn ValueError: "X has 13 features, but GradientBoosting expects 18"** | Feature vector was not one-hot encoded or order is scrambled | Ensure Flask constructs DataFrame using `feature_columns.pkl` with categorical dummy variables `ca_1..ca_?` and `thal_6..thal_?`. |
| **PDF Download returns 403 Forbidden** | User is not the owner of the prediction and is not an admin | Log in with the account that created the prediction, or with an administrator account. |
| **Medical report upload returns 413 Payload Too Large** | Document exceeds the 12 MB upload limit | Ensure uploaded document is under 12 MB or compress oversized PDFs before uploading. |

---

## 23. Security Architecture

- **BOLA / IDOR Protection:** Multi-tenant record isolation ensures standard users can query, view, or download only predictions matching their authenticated `userId`.
- **Stateless Authentication:** JSON Web Tokens (JWT) signed with HMAC-SHA256 containing user ID, email, and role. Expire automatically after 24 hours.
- **Cryptographic Password Hashing:** BCrypt algorithm with a cost factor of 10 rounds; plaintext passwords are never stored or logged.
- **No Hardcoded Credentials:** Automatic backdoors have been removed; secure 256-bit JWT secret is enforced.
- **Ephemeral Medical Data Processing:** Uploaded medical files are processed in-memory or in ephemeral temp buffers and unlinked immediately.
- **Data Retention & TTL:** Guest predictions are tagged with `expiresAt` and automatically purged after 24 hours by MongoDB's background TTL thread.

---

## 24. Medical Disclaimer

> ### IMPORTANT CLINICAL NOTICE
> **This system provides an ML-based heart disease risk prediction for educational and decision-support purposes only. It is NOT a medical diagnosis and must NOT replace professional clinical evaluation, laboratory diagnostics, or medical consultations by licensed healthcare practitioners.**

---

## 25. Viva & Project Evaluation Defense Guide

1. **Why Gradient Boosting Classifier?**
   - In clinical risk prediction, decision trees handle non-linear interactions and heterogeneous medical features without requiring strict Gaussian assumptions.
   - Gradient Boosting builds sequential weak learners, correcting prior classification errors and achieving the highest test accuracy (90.16%) among all 6 evaluated algorithms.

2. **Why a Multi-Service Architecture (Spring Boot + Flask)?**
   - **Separation of Concerns:** Python is the industry standard for ML and clinical NLP document extraction, while Java / Spring Boot provides enterprise security, concurrency, static typing, and robust database management.
   - **Scalability:** The Flask ML inference service can be scaled independently on compute nodes behind a private network without exposing ML models to the public internet.

3. **How Does Medical Document Extraction Prevent False Hallucinations?**
   - The engine utilizes rule-based NLP and regular expressions rather than an unconstrained generative LLM, guaranteeing deterministic parameter extraction grounded in verified clinical ranges.
   - A mandatory two-stage review workflow presents every extracted entity with an explicit confidence status (`EXTRACTED`, `MANUAL_REVIEW`, `MISSING`), requiring user review and confirmation before inference is executed.

---

**Heart Disease Prediction** — *Engineered with precision for clinical decision support.*
