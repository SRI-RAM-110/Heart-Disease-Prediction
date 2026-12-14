"""
Reproducible, Leak-Free ML Training & Evaluation Pipeline
Project: Heart Disease Prediction
Academic Title: Machine Learning-Based Prediction of Heart Disease Using Patient Health Data

Fixes all methodological issues identified in AUDIT-004 and AUDIT-007:
  1. Converts '?' placeholders to NaN and imputes inside the training pipeline.
  2. Performs stratified 80/20 train/test split BEFORE any preprocessing.
  3. One-hot encodes nominal categorical variables (cp, restecg, slope, ca, thal).
  4. Applies StandardScaler to numerical features inside model pipelines.
  5. Runs 5-fold StratifiedKFold CV and GridSearchCV strictly on X_train, y_train.
  6. Uses a single unified decision threshold (0.50) across training and inference.
  7. Evaluates the exact serialized best_estimator_ on the held-out X_test.

Usage:
  python train_pipeline.py --data path/to/cleveland.csv --output-dir models/revalidated
"""

import argparse
import json
import os
import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import GradientBoostingClassifier, RandomForestClassifier
from sklearn.impute import SimpleImputer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import GridSearchCV, StratifiedKFold, cross_val_score, train_test_split
from sklearn.naive_bayes import GaussianNB
from sklearn.neighbors import KNeighborsClassifier
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, StandardScaler
from sklearn.tree import DecisionTreeClassifier

NUMERIC_FEATURES = ["age", "trestbps", "chol", "thalach", "oldpeak"]
BINARY_FEATURES = ["sex", "fbs", "exang"]
NOMINAL_CATEGORICAL_FEATURES = ["cp", "restecg", "slope", "ca", "thal"]
RANDOM_STATE = 42
DECISION_THRESHOLD = 0.50


def load_cleveland_dataset(csv_path: str):
    if not os.path.exists(csv_path):
        raise FileNotFoundError(
            f"Original Cleveland dataset not found at '{csv_path}'. "
            "Provide the authentic UCI Cleveland dataset (303 records, 14 attributes)."
        )

    df = pd.read_csv(csv_path, na_values=["?", "NA", ""])
    expected_cols = NUMERIC_FEATURES + BINARY_FEATURES + NOMINAL_CATEGORICAL_FEATURES + ["target"]
    missing_cols = [c for c in expected_cols if c not in df.columns]
    if missing_cols:
        raise ValueError(f"Dataset is missing expected columns: {missing_cols}")

    # Binarize target: 0 = No Disease, 1..4 = Heart Disease
    df["target"] = df["target"].apply(lambda x: 0 if int(x) == 0 else 1)

    for col in NOMINAL_CATEGORICAL_FEATURES:
        df[col] = df[col].astype("object")

    X = df.drop(columns=["target"])
    y = df["target"]
    return X, y, len(df)


def build_preprocessor(scale_numeric: bool = True) -> ColumnTransformer:
    num_steps = [("imputer", SimpleImputer(strategy="median"))]
    if scale_numeric:
        num_steps.append(("scaler", StandardScaler()))

    bin_steps = [("imputer", SimpleImputer(strategy="most_frequent"))]

    cat_steps = [
        ("imputer", SimpleImputer(strategy="most_frequent")),
        ("onehot", OneHotEncoder(handle_unknown="ignore", drop="first")),
    ]

    return ColumnTransformer(
        transformers=[
            ("num", Pipeline(num_steps), NUMERIC_FEATURES),
            ("bin", Pipeline(bin_steps), BINARY_FEATURES),
            ("cat", Pipeline(cat_steps), NOMINAL_CATEGORICAL_FEATURES),
        ]
    )


def evaluate_binary(y_true, y_prob, threshold: float = DECISION_THRESHOLD):
    y_pred = (y_prob >= threshold).astype(int)
    tn, fp, fn, tp = confusion_matrix(y_true, y_pred).ravel()
    return {
        "accuracy": round(float(accuracy_score(y_true, y_pred)), 4),
        "precision": round(float(precision_score(y_true, y_pred, zero_division=0)), 4),
        "recall": round(float(recall_score(y_true, y_pred, zero_division=0)), 4),
        "specificity": round(float(tn / (tn + fp)) if (tn + fp) > 0 else 0.0, 4),
        "f1_score": round(float(f1_score(y_true, y_pred, zero_division=0)), 4),
        "roc_auc": round(float(roc_auc_score(y_true, y_prob)), 4),
        "confusion_matrix": {"tn": int(tn), "fp": int(fp), "fn": int(fn), "tp": int(tp)},
    }


def main():
    parser = argparse.ArgumentParser(description="Reproducible Heart Disease Prediction ML Pipeline")
    parser.add_argument("--data", required=True, help="Path to cleveland.csv")
    parser.add_argument("--output-dir", default="models/revalidated", help="Output directory for pipeline & metrics")
    args = parser.parse_args()

    X, y, total_rows = load_cleveland_dataset(args.data)

    # Split BEFORE any preprocessing
    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.20, random_state=RANDOM_STATE, stratify=y
    )

    cv = StratifiedKFold(n_splits=5, shuffle=True, random_state=RANDOM_STATE)

    classifiers = {
        "Decision Tree": DecisionTreeClassifier(
            criterion="entropy", max_depth=4, min_samples_split=5, min_samples_leaf=3, random_state=RANDOM_STATE
        ),
        "Logistic Regression": LogisticRegression(solver="liblinear", max_iter=1000, random_state=RANDOM_STATE),
        "Gaussian Naive Bayes": GaussianNB(),
        "K-Nearest Neighbors": KNeighborsClassifier(n_neighbors=5, metric="euclidean"),
        "Random Forest": RandomForestClassifier(
            n_estimators=500, max_depth=8, min_samples_split=3, min_samples_leaf=1,
            max_features="sqrt", random_state=RANDOM_STATE
        ),
        "Gradient Boosting": GradientBoostingClassifier(
            learning_rate=0.1, n_estimators=100, max_depth=3, random_state=RANDOM_STATE
        ),
    }

    comparison_results = {}
    for name, clf in classifiers.items():
        pipe = Pipeline([
            ("preprocessor", build_preprocessor(scale_numeric=True)),
            ("classifier", clf),
        ])
        cv_scores = cross_val_score(pipe, X_train, y_train, cv=cv, scoring="accuracy")
        pipe.fit(X_train, y_train)
        y_prob = pipe.predict_proba(X_test)[:, 1]
        metrics = evaluate_binary(y_test, y_prob)
        metrics["cv_mean_accuracy"] = round(float(cv_scores.mean()), 4)
        metrics["cv_std_accuracy"] = round(float(cv_scores.std()), 4)
        comparison_results[name] = metrics

    # Hyperparameter tuning for Gradient Boosting strictly on X_train
    gb_pipe = Pipeline([
        ("preprocessor", build_preprocessor(scale_numeric=True)),
        ("classifier", GradientBoostingClassifier(random_state=RANDOM_STATE)),
    ])
    param_grid = {
        "classifier__learning_rate": [0.01, 0.05, 0.1],
        "classifier__n_estimators": [50, 100, 150],
        "classifier__max_depth": [2, 3, 4],
    }
    grid = GridSearchCV(gb_pipe, param_grid, cv=cv, scoring="accuracy", n_jobs=-1)
    grid.fit(X_train, y_train)

    best_pipeline = grid.best_estimator_
    tuned_y_prob = best_pipeline.predict_proba(X_test)[:, 1]
    tuned_test_metrics = evaluate_binary(y_test, tuned_y_prob)

    os.makedirs(args.output_dir, exist_ok=True)
    pipeline_path = os.path.join(args.output_dir, "heart_disease_pipeline.pkl")
    report_path = os.path.join(args.output_dir, "evaluation_report.json")

    joblib.dump(best_pipeline, pipeline_path)

    report = {
        "dataset": args.data,
        "total_records": total_rows,
        "train_records": len(X_train),
        "test_records": len(X_test),
        "random_state": RANDOM_STATE,
        "decision_threshold": DECISION_THRESHOLD,
        "grid_search_best_params": grid.best_params_,
        "grid_search_cv_accuracy": round(float(grid.best_score_), 4),
        "tuned_model_test_metrics": tuned_test_metrics,
        "classifier_comparison": comparison_results,
    }
    with open(report_path, "w", encoding="utf-8") as f:
        json.dump(report, f, indent=2)

    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
