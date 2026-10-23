# Machine Learning Audit Document (ML_AUDIT)

**Project Title:** HeartRisk Prediction — Clinical Decision-Support System  
**Research Paper:** *Machine Learning–Based Prediction of Heart Disease Using Patient Health Data*  
**Research Notebook:** `FinalResearchPaper.ipynb`  
**Model Artifact:** `heart_disease_model.pkl`  
**Feature Ordering Artifact:** `feature_columns.pkl`  
**Date of Audit:** 2026-09-08  
**Audit Status:** COMPLETE & VERIFIED  

---

## 1. Dataset Overview
- **Source:** UCI Machine Learning Repository (Cleveland Heart Disease Database)
- **Clinical Origin:** V.A. Medical Center, Long Beach and Cleveland Clinic Foundation (Robert Detrano, M.D., Ph.D.)
- **URL:** `https://archive.ics.uci.edu/dataset/45/heart%2Bdisease`
- **Domain:** Cardiovascular health risk assessment based on demographic, symptomatic, and clinical diagnostic measurements.

---

## 2. Dataset Size & Structure
- **Total Instances:** 303 patient records.
- **Attributes:** 14 attributes in total (13 clinical features + 1 target variable).
- **Split Ratio:** 80% Training (242 instances), 20% Testing (61 instances).
- **Stratification:** Stratified by target variable (`stratify=y, random_state=42`) to preserve class proportions.
- **Class Proportions in Test Set:** 33 No Disease (class 0), 28 Heart Disease (class 1).

---

## 3. Input Features (Raw 13 Attributes)
1. **`age`**: Age in years (numerical, 29 to 77).
2. **`sex`**: Biological sex (binary: `1 = male`, `0 = female`).
3. **`cp`**: Chest pain type (categorical/ordinal: `1 = typical angina`, `2 = atypical angina`, `3 = non-anginal pain`, `4 = asymptomatic`).
4. **`trestbps`**: Resting blood pressure in mm Hg on admission to hospital (numerical, 94 to 200).
5. **`chol`**: Serum cholesterol in mg/dl (numerical, 126 to 564).
6. **`fbs`**: Fasting blood sugar > 120 mg/dl (binary: `1 = true`, `0 = false`).
7. **`restecg`**: Resting electrocardiographic results (`0 = normal`, `1 = ST-T wave abnormality`, `2 = showing probable or definite left ventricular hypertrophy by Estes' criteria`).
8. **`thalach`**: Maximum heart rate achieved during exercise (numerical, 71 to 202).
9. **`exang`**: Exercise-induced angina (binary: `1 = yes`, `0 = no`).
10. **`oldpeak`**: ST depression induced by exercise relative to rest (numerical, 0.0 to 6.2).
11. **`slope`**: Slope of the peak exercise ST segment (`1 = upsloping`, `2 = flat`, `3 = downsloping`).
12. **`ca`**: Number of major vessels (0–3) colored by fluoroscopy (contains missing values `'?'` in raw dataset).
13. **`thal`**: Thallium heart scan defect (`3 = normal`, `6 = fixed defect`, `7 = reversable defect`, contains missing values `'?'` in raw dataset).

---

## 4. Target Variable
- **Attribute Name:** `target` (in original dataset sometimes labeled `num`).
- **Raw Range:** Integer values `0, 1, 2, 3, 4`.
  - `0`: Absence of heart disease (< 50% diameter narrowing).
  - `1, 2, 3, 4`: Presence of heart disease in increasing severity.
- **Raw Distribution:**
  - `0`: 164 instances
  - `1`: 55 instances
  - `2`: 36 instances
  - `3`: 35 instances
  - `4`: 13 instances

---

## 5. Target Transformation
- **Transformation Formula:** `df['target'] = df['target'].apply(lambda x: 0 if x == 0 else 1)`
- **Resulting Classes:**
  - `0 = No Disease` (164 records, 54.1%)
  - `1 = Heart Disease Present` (139 records, 45.9%)
- **Class Balance:** Relatively balanced distribution, suitable for standard accuracy, precision, and recall metrics without severe class-imbalance reweighting.

---

## 6. Missing-Value Handling & Discrepancy Analysis
- **Paper Statement:** The paper states: *"Out of 303 records in the original Cleveland Heart Disease dataset, 6 records are dropped because they have missing values. This results in a clean dataset leaving 297 records for processing."*
- **Notebook Verification:**
  - In `FinalResearchPaper.ipynb` (Cell 6): `df = df.dropna()`.
  - Because missing values in `cleveland.csv` were encoded as string question marks (`'?'`) rather than null/NaN, `df.dropna()` dropped **0 rows**.
  - `df.shape` remained `(303, 14)`.
  - Columns `ca` and `thal` retained their `'?'` string tokens and were typed as `object`.
  - When `pd.get_dummies(df, drop_first=True)` was applied, dummy columns `ca_?` (4 cases) and `thal_?` (2 cases) were explicitly created.
- **Production Artifact Authority:** The trained model `heart_disease_model.pkl` and `feature_columns.pkl` were trained on all 18 features (including `ca_?` and `thal_?`). The production deployment adheres strictly to the 18-feature schema.

---

## 7. Categorical Features
- **Encoded with Dummies:**
  - `ca`: original values `['0', '1', '2', '3', '?']`
  - `thal`: original values `['3', '6', '7', '?']`
- **Kept as Numerical/Ordinal:**
  - `sex` (0, 1)
  - `cp` (1, 2, 3, 4)
  - `fbs` (0, 1)
  - `restecg` (0, 1, 2)
  - `exang` (0, 1)
  - `slope` (1, 2, 3)

---

## 8. Numerical Features
- `age` (continuous integer)
- `trestbps` (continuous integer)
- `chol` (continuous integer)
- `thalach` (continuous integer)
- `oldpeak` (continuous float)

---

## 9. Feature Encoding Method
- **Method:** Pandas `get_dummies` with `drop_first=True`.
- **Dropped Baselines:**
  - For `ca`: Baseline `'0'` was dropped.
    - If `ca == 0`: `ca_1 = 0, ca_2 = 0, ca_3 = 0, ca_? = 0`
    - If `ca == 1`: `ca_1 = 1, ca_2 = 0, ca_3 = 0, ca_? = 0`
    - If `ca == 2`: `ca_1 = 0, ca_2 = 1, ca_3 = 0, ca_? = 0`
    - If `ca == 3`: `ca_1 = 0, ca_2 = 0, ca_3 = 1, ca_? = 0`
    - If `ca == '?'` (unknown): `ca_1 = 0, ca_2 = 0, ca_3 = 0, ca_? = 1`
  - For `thal`: Baseline `'3'` (normal) was dropped.
    - If `thal == 3` (normal): `thal_6 = 0, thal_7 = 0, thal_? = 0`
    - If `thal == 6` (fixed defect): `thal_6 = 1, thal_7 = 0, thal_? = 0`
    - If `thal == 7` (reversable defect): `thal_6 = 0, thal_7 = 1, thal_? = 0`
    - If `thal == '?'` (unknown): `thal_6 = 0, thal_7 = 0, thal_? = 1`

---

## 10 & 11. Feature Names & Exact Ordering (18 Features)
As recorded in `feature_columns.pkl`:

| Index | Feature Name | Type | Description |
|---|---|---|---|
| 0 | `age` | Float/Int | Age in years |
| 1 | `sex` | Binary (0/1) | 1 = male, 0 = female |
| 2 | `cp` | Discrete (1-4) | Chest pain type |
| 3 | `trestbps` | Float/Int | Resting blood pressure (mm Hg) |
| 4 | `chol` | Float/Int | Serum cholesterol (mg/dl) |
| 5 | `fbs` | Binary (0/1) | Fasting blood sugar > 120 mg/dl |
| 6 | `restecg` | Discrete (0-2) | Resting ECG results |
| 7 | `thalach` | Float/Int | Maximum heart rate achieved |
| 8 | `exang` | Binary (0/1) | Exercise-induced angina (1=yes, 0=no) |
| 9 | `oldpeak` | Float | ST depression induced by exercise |
| 10 | `slope` | Discrete (1-3) | Slope of the peak exercise ST segment |
| 11 | `ca_1` | Binary (0/1) | 1 vessel colored by fluoroscopy |
| 12 | `ca_2` | Binary (0/1) | 2 vessels colored by fluoroscopy |
| 13 | `ca_3` | Binary (0/1) | 3 vessels colored by fluoroscopy |
| 14 | `ca_?` | Binary (0/1) | Unknown vessel count indicator |
| 15 | `thal_6` | Binary (0/1) | Thallium fixed defect |
| 16 | `thal_7` | Binary (0/1) | Thallium reversable defect |
| 17 | `thal_?` | Binary (0/1) | Unknown thallium defect indicator |

---

## 12. Models Evaluated in Research
Six supervised machine learning models were systematically evaluated:
1. **Decision Tree (DT):** Baseline interpretable tree-structured classifier.
2. **Logistic Regression (LR):** Baseline linear probabilistic classifier.
3. **Naive Bayes (NB - GaussianNB):** Conditional independence probabilistic model.
4. **K-Nearest Neighbor (KNN):** Distance-based instance learner ($k=5$, Euclidean metric).
5. **Random Forest (RF):** Bagging ensemble of randomized decision trees ($B=500$).
6. **Gradient Boosting (GB):** Sequential boosting ensemble focusing on residual errors.

---

## 13. Model Hyperparameters

### Research Baseline Configurations:
- **Decision Tree:** `criterion='entropy', max_depth=4, min_samples_split=5, min_samples_leaf=3, random_state=42`
- **Logistic Regression:** `solver='liblinear', max_iter=1000, random_state=42`
- **Naive Bayes:** Default `GaussianNB()`
- **KNN:** `n_neighbors=5, metric='euclidean'`
- **Random Forest:** `n_estimators=500, max_depth=8, min_samples_split=3, min_samples_leaf=1, max_features='sqrt', bootstrap=True, random_state=42`
- **Initial Gradient Boosting:** `learning_rate=0.1, n_estimators=100, max_depth=3, random_state=42`

### Hyperparameter Tuning via GridSearchCV:
- **Parameter Grid:** `{"learning_rate": [0.01, 0.05, 0.1], "n_estimators": [50, 100, 150], "max_depth": [2, 3, 4]}`
- **Cross-Validation:** 5-Fold Stratified Cross-Validation (`cv=5, scoring="accuracy"`)
- **Best Grid Parameters:** `{'learning_rate': 0.1, 'max_depth': 2, 'n_estimators': 50}`
- **Best CV Accuracy Score:** `0.8011` (80.11%)
- **95% Confidence Interval for CV:** `[73.42%, 87.60%]`

---

## 14. Evaluation Metrics
- **Accuracy:** $(TP + TN) / (TP + TN + FP + FN)$
- **Precision:** $TP / (TP + FP)$
- **Recall / Sensitivity:** $TP / (TP + FN)$
- **Specificity:** $TN / (TN + FP)$
- **F1-Score:** $2 \times (\text{Precision} \times \text{Recall}) / (\text{Precision} + \text{Recall})$
- **False Positive Rate (FPR):** $FP / (TN + FP) = 1 - \text{Specificity}$
- **False Negative Rate (FNR):** $FN / (TP + FN) = 1 - \text{Recall}$
- **Receiver Operating Characteristic (ROC) & Area Under Curve (AUC)**
- **Precision-Recall Curve (PRC)**
- **Confusion Matrix Analysis**

---

## 15. Reported Research Results

### Model Performance Comparison Table (Test Set, N = 61):

| Classifier | Accuracy (%) | Precision | Recall | F1-Score | Sensitivity | Specificity |
|---|---|---|---|---|---|---|
| **Decision Tree (DT)** | 73.77% | 0.833 | 0.536 | 0.652 | 0.536 | 0.909 |
| **Logistic Regression (LR)** | 86.88% | 0.833 | 0.893 | 0.862 | 0.893 | 0.848 |
| **Naive Bayes (NB)** | 68.85% | 0.714 | 0.536 | 0.612 | 0.536 | 0.818 |
| **K-Nearest Neighbor (KNN)** | 73.77% | 0.800 | 0.571 | 0.667 | 0.571 | 0.879 |
| **Random Forest (RF)** | 88.52% | 0.839 | 0.929 | 0.881 | 0.929 | 0.848 |
| **Gradient Boosting (GBT)** | **90.16%** | **0.844** | **0.964** | **0.900** | **0.964** | **0.848** |

### Gradient Boosting Test Confusion Matrix (Test Set, N = 61):
- **True Negatives (TN):** 28 (Correctly classified No Disease)
- **False Positives (FP):** 5 (No Disease misclassified as Disease)
- **False Negatives (FN):** 1 (Disease misclassified as No Disease)
- **True Positives (TP):** 27 (Correctly classified Disease)
- **Total:** $28 + 5 + 1 + 27 = 61$
- **FPR:** $5 / (28 + 5) = 0.1515$ (15.15%)
- **FNR:** $1 / (27 + 1) = 0.0357$ (3.57%)

---

## 16. Final Trained Model Artifact
- **File Name:** `heart_disease_model.pkl`
- **Class:** `sklearn.ensemble._gb.GradientBoostingClassifier`
- **Exact Parameters in Pickled Object:**
  - `learning_rate`: 0.1
  - `max_depth`: 2
  - `n_estimators`: 50
  - `loss`: `'log_loss'`
  - `criterion`: `'friedman_mse'`
  - `min_samples_split`: 2
  - `min_samples_leaf`: 1
  - `random_state`: 42
  - `subsample`: 1.0
  - `n_features_in_`: 18
- **Supports `predict_proba`:** YES (Binary probability array `[P(No Disease), P(Heart Disease)]`).

---

## 17. Model Serialization Method
- Serialized using: `joblib.dump(gb, "heart_disease_model.pkl")`
- Feature columns serialized using: `joblib.dump(X.columns.tolist(), "feature_columns.pkl")`

---

## 18. Model Artifact Compatibility
- **Trained with:** Python 3.10+, scikit-learn 1.6.1, joblib 1.5.3.
- **Production Environment:** Python 3.12.10, scikit-learn 1.6.1, joblib 1.5.3.
- **Verification Status:** Loaded and verified via live synthetic test vectors without warnings or errors.

---

## 19. Inference Requirements
- The model requires a 2D numerical array or `pandas.DataFrame` with shape `(N, 18)` where the column order strictly matches `feature_columns.pkl`.
- Passing raw patient inputs directly without converting `ca` and `thal` into their corresponding dummy indicator flags will cause incorrect shape or invalid predictions.
- The Flask ML service must implement deterministic conversion:
  ```python
  # ca encoding
  ca_1 = 1 if ca == 1 else 0
  ca_2 = 1 if ca == 2 else 0
  ca_3 = 1 if ca == 3 else 0
  ca_q = 1 if str(ca) in ('?', 'unknown') else 0
  
  # thal encoding
  thal_6 = 1 if thal == 6 else 0
  thal_7 = 1 if thal == 7 else 0
  thal_q = 1 if str(thal) in ('?', 'unknown') else 0
  ```

---

## 20. Feature Importance Ranking (Trained Model)
Extracted directly from `heart_disease_model.pkl.feature_importances_`:

| Rank | Feature | Importance | Interpretation |
|---|---|---|---|
| 1 | `thal_7` | 0.2915 (29.15%) | Reversible defect in Thallium stress test |
| 2 | `cp` | 0.2251 (22.51%) | Chest pain type (asymptomatic is high risk) |
| 3 | `thalach` | 0.0960 (9.60%) | Maximum heart rate achieved |
| 4 | `oldpeak` | 0.0679 (6.79%) | ST depression induced by exercise |
| 5 | `ca_1` | 0.0573 (5.73%) | 1 major vessel colored by fluoroscopy |
| 6 | `age` | 0.0562 (5.62%) | Patient age in years |
| 7 | `sex` | 0.0484 (4.84%) | Biological sex (males have higher prevalence) |
| 8 | `slope` | 0.0320 (3.20%) | Slope of peak exercise ST segment |
| 9 | `chol` | 0.0275 (2.75%) | Serum cholesterol |
| 10 | `ca_2` | 0.0264 (2.64%) | 2 major vessels colored by fluoroscopy |
| 11 | `ca_3` | 0.0219 (2.19%) | 3 major vessels colored by fluoroscopy |
| 12 | `exang` | 0.0190 (1.90%) | Exercise-induced angina |
| 13 | `trestbps` | 0.0174 (1.74%) | Resting blood pressure |
| 14 | `restecg` | 0.0105 (1.05%) | Resting electrocardiographic results |
| 15 | `thal_?` | 0.0029 (0.29%) | Unknown thallium defect |
| 16 | `fbs` | 0.0000 (0.00%) | Fasting blood sugar > 120 mg/dl |
| 17 | `ca_?` | 0.0000 (0.00%) | Unknown vessel count indicator |
| 18 | `thal_6` | 0.0000 (0.00%) | Fixed thallium defect |

---

## 21. Summary of Discrepancies & Resolutions

1. **Initial GB vs Tuned GB in Research:**
   - In Cell 26 of `FinalResearchPaper.ipynb`, an untuned `GradientBoostingClassifier(learning_rate=0.1, n_estimators=100, max_depth=3, random_state=42)` was fitted on the 80:20 split and scored **90.16%** on `X_test`. This exact score (90.16%) is what is reported in Table II, Table IV, Table VI, and Table VII of the paper.
   - In Cell 29–30, `GridSearchCV` evaluated `n_estimators=50, max_depth=2, learning_rate=0.1` and stored that tuned estimator back into variable `gb`.
   - In Cell 58, `joblib.dump(gb, "heart_disease_model.pkl")` dumped the **tuned** estimator (`max_depth=2, n_estimators=50`).
   - **Resolution:** The application deploys the authoritative pickled artifact `heart_disease_model.pkl` (`n_estimators=50, max_depth=2`). On the Research page, we clearly explain both the reported 90.16% test benchmark and the tuned 5-fold cross-validated estimator configuration.

2. **Missing Values Treatment:**
   - Paper states 6 records were dropped (from 303 to 297).
   - Notebook kept 303 records and created `ca_?` and `thal_?` dummies.
   - **Resolution:** Production feature pipeline supports the exact 18 features expected by the serialized model, correctly handling optional missing values as well as normal categories.
