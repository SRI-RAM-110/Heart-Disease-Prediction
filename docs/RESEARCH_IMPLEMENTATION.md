# Research Implementation & Technical Mapping

**Project Title:** HeartRisk Prediction — Clinical Decision-Support System  
**Research Reference:** *Machine Learning–Based Prediction of Heart Disease Using Patient Health Data*  
**Research Notebook:** `FinalResearchPaper.ipynb`  
**Deployment Model:** `heart_disease_model.pkl`  
**Feature Columns:** `feature_columns.pkl`  

---

## 1. Executive Summary & Research Context
Cardiovascular diseases (CVDs) remain the leading contributor to global mortality, claiming approximately 17.9 million lives annually according to the World Health Organization (WHO). Clinical diagnosis involves the evaluation of heterogeneous biomarkers—ranging from non-invasive electrocardiograms (ECG) and blood chemistry to invasive coronary fluoroscopy.

The companion academic research paper and exploratory Jupyter notebook (`FinalResearchPaper.ipynb`) investigate the application of supervised machine learning algorithms to identify cardiovascular risk. This software engineering project bridges the gap between offline empirical data science and production-grade software delivery by deploying the authoritative trained model within an enterprise multi-tier architecture.

---

## 2. Dataset & Preprocessing Pipeline

### 2.1 Raw Dataset Attributes
The study employs the benchmark **Cleveland Heart Disease dataset** (UCI Machine Learning Repository):
- **Instances:** 303 patient records.
- **Attributes:** 14 attributes (13 clinical predictors and 1 target).

```
1. age      : Continuous (29 to 77)
2. sex      : Categorical (1 = male, 0 = female)
3. cp       : Ordinal (1 = typical angina, 2 = atypical angina, 3 = non-anginal pain, 4 = asymptomatic)
4. trestbps : Continuous (94 to 200 mm Hg)
5. chol     : Continuous (126 to 564 mg/dl)
6. fbs      : Binary (1 = > 120 mg/dl, 0 = <= 120 mg/dl)
7. restecg  : Discrete (0 = normal, 1 = ST-T wave abnormality, 2 = left ventricular hypertrophy)
8. thalach  : Continuous (71 to 202 bpm)
9. exang    : Binary (1 = yes, 0 = no)
10. oldpeak : Continuous (0.0 to 6.2 mm)
11. slope   : Discrete (1 = upsloping, 2 = flat, 3 = downsloping)
12. ca      : Categorical (0, 1, 2, 3, or '?')
13. thal    : Categorical (3 = normal, 6 = fixed defect, 7 = reversible defect, or '?')
14. target  : Discrete (0 = absence; 1, 2, 3, 4 = presence of heart disease)
```

### 2.2 Preprocessing Transformation
1. **Target Binarization:**
   $$\text{Target}_{\text{binary}} = \begin{cases} 0 & \text{if } \text{target} = 0 \text{ (No Disease)} \\ 1 & \text{if } \text{target} \ge 1 \text{ (Heart Disease Present)} \end{cases}$$
2. **Missing-Value Handling & Categorical Encoding:**
   In `cleveland.csv`, missing values in `ca` and `thal` were represented by `'?'`. With `pd.get_dummies(df, drop_first=True)`:
   - For `ca`, baseline `'0'` was dropped: generated features are `ca_1`, `ca_2`, `ca_3`, `ca_?`.
   - For `thal`, baseline `'3'` (normal) was dropped: generated features are `thal_6`, `thal_7`, `thal_?`.
   - Total resulting feature count: **18 features**.

---

## 3. Comparative Evaluation of Models

Six supervised algorithms were evaluated under an 80:20 stratified split ($N_{\text{train}} = 242, N_{\text{test}} = 61$):

| Model | Accuracy | Precision | Recall (Sensitivity) | Specificity | F1-Score |
|---|---|---|---|---|---|
| **Decision Tree (DT)** | 73.77% | 0.833 | 0.536 | 0.909 | 0.652 |
| **Logistic Regression (LR)** | 86.88% | 0.833 | 0.893 | 0.848 | 0.862 |
| **Naive Bayes (NB)** | 68.85% | 0.714 | 0.536 | 0.818 | 0.612 |
| **K-Nearest Neighbor (KNN)** | 73.77% | 0.800 | 0.571 | 0.879 | 0.667 |
| **Random Forest (RF)** | 88.52% | 0.839 | 0.929 | 0.848 | 0.881 |
| **Gradient Boosting (GBT)** | **90.16%** | **0.844** | **0.964** | **0.848** | **0.900** |

### Why Gradient Boosting Performed Best
Gradient Boosting sequentially builds shallow decision trees, where each successive estimator directly optimizes the negative gradient of the loss function (log-loss):
$$F_m(x) = F_{m-1}(x) + \eta \cdot h_m(x)$$
This mechanism efficiently captures non-linear interactions between continuous biomarkers (such as ST depression and max heart rate) and categorical indicators (such as reversible thallium defect and chest pain type), resulting in a high sensitivity of **96.43%** with only **1 missed positive case** in the test set.

---

## 4. Production Integration Architecture

```
+--------------------------------------------------------------------+
|                         CLIENT BROWSER                             |
|          HTML5 + CSS3 + Vanilla JavaScript + Bootstrap 5           |
+---------------------------------+----------------------------------+
                                  |
                                  | REST API / JSON (with JWT)
                                  v
+--------------------------------------------------------------------+
|                    SPRING BOOT 3 (Java 21)                         |
|   - SecurityFilterChain (Stateless JWT, BCrypt, Role Guards)       |
|   - Controller Layer (Auth, Users, Predictions, Admin, Health)     |
|   - Service Layer (Business rules, user isolation, PDF reporting)  |
+------------------+------------------------------+------------------+
                   |                              |
      MongoDB URI  |                              | HTTP Client
                   v                              v
+-----------------------------+    +---------------------------------+
|        MONGODB ATLAS        |    |       FLASK ML SERVICE          |
|  - Collection: users        |    |   - Validates clinical inputs   |
|  - Collection: predictions  |    |   - Maps to 18-feature vector   |
+-----------------------------+    |   - Joblib loads pickled model  |
                                   +----------------+----------------+
                                                    |
                                                    v
                                       heart_disease_model.pkl
                                       feature_columns.pkl
```

### Deterministic Feature Mapping in Flask
To guarantee that `heart_disease_model.pkl` receives inputs identical to its training distribution, Flask implements the deterministic vector constructor:

```python
# Raw inputs -> 18-column DataFrame
features = {
    'age': data['age'], 'sex': data['sex'], 'cp': data['cp'],
    'trestbps': data['trestbps'], 'chol': data['chol'], 'fbs': data['fbs'],
    'restecg': data['restecg'], 'thalach': data['thalach'],
    'exang': data['exang'], 'oldpeak': data['oldpeak'], 'slope': data['slope'],
    'ca_1': 1.0 if str(data['ca']) == '1' else 0.0,
    'ca_2': 1.0 if str(data['ca']) == '2' else 0.0,
    'ca_3': 1.0 if str(data['ca']) == '3' else 0.0,
    'ca_?': 1.0 if str(data['ca']) in ('?', '-1') else 0.0,
    'thal_6': 1.0 if str(data['thal']) == '6' else 0.0,
    'thal_7': 1.0 if str(data['thal']) == '7' else 0.0,
    'thal_?': 1.0 if str(data['thal']) in ('?', '-1') else 0.0
}
df_input = pd.DataFrame([features])[feature_columns]
prediction = model.predict(df_input)[0]
probability = model.predict_proba(df_input)[0][1]
```

---

## 5. Explainability & Feature Importance
The trained model weights features according to their normalized impurity reduction:
1. `thal_7` (Reversible Defect): **29.15%**
2. `cp` (Chest Pain Type): **22.51%**
3. `thalach` (Max Heart Rate Achieved): **9.60%**
4. `oldpeak` (ST Depression): **6.79%**
5. `ca_1` (1 Vessel Colored): **5.73%**
6. `age` (Patient Age): **5.62%**

*Educational Note:* Feature importance represents **global model behavior** across the training dataset and does not assert single-variable causation for an individual patient.

---

## 6. Clinical & Software Limitations
- **Dataset Scope:** Derived from the Cleveland Clinic Foundation dataset (303 records). Generalization to broad, contemporary demographics requires training on multi-center clinical cohorts.
- **Decision-Support Scope:** The system is engineered as an educational and clinical decision-support assistant; it does not replace physician consultation, diagnostic angiography, or laboratory testing.
