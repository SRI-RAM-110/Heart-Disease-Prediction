import os
import re
import io
import logging
from typing import Dict, Any, List, Tuple, Optional
import pymupdf  # PyMuPDF (fitz)
from PIL import Image

try:
    import docx
except ImportError:
    docx = None

try:
    import pytesseract
except ImportError:
    pytesseract = None

logger = logging.getLogger("HeartRisk-Extractor")

MAX_FILE_SIZE = int(os.getenv("MAX_UPLOAD_SIZE_BYTES", 12 * 1024 * 1024))  # 12 MB default

SUPPORTED_EXTENSIONS = {".pdf", ".docx", ".doc", ".jpg", ".jpeg", ".png"}

# Magic byte signatures
MAGIC_SIGNATURES = {
    "pdf": b"%PDF-",
    "docx": b"PK\x03\x04",
    "doc": b"\xD0\xCF\x11\xE0\xA1\xB1\x1A\xE1",
    "png": b"\x89PNG\r\n\x1a\n",
    "jpeg": b"\xFF\xD8\xFF"
}

def detect_file_type(file_bytes: bytes, filename: str) -> str:
    """Verifies file extension and magic byte signature."""
    ext = os.path.splitext(filename.lower())[1]
    if ext not in SUPPORTED_EXTENSIONS:
        raise ValueError(f"Unsupported file extension '{ext}'. Supported formats: PDF, DOCX, DOC, JPG, JPEG, PNG.")

    if len(file_bytes) > MAX_FILE_SIZE:
        raise ValueError(f"File size exceeds maximum allowed limit of {MAX_FILE_SIZE // (1024 * 1024)} MB.")

    if len(file_bytes) < 4:
        raise ValueError("File is empty or corrupted (too small).")

    if ext == ".pdf":
        if not file_bytes.startswith(MAGIC_SIGNATURES["pdf"]):
            raise ValueError("Corrupted or invalid PDF signature.")
        return "pdf"
    elif ext == ".docx":
        if not file_bytes.startswith(MAGIC_SIGNATURES["docx"]):
            raise ValueError("Corrupted or invalid DOCX signature.")
        return "docx"
    elif ext == ".doc":
        if not file_bytes.startswith(MAGIC_SIGNATURES["doc"]):
            raise ValueError("Corrupted or invalid legacy DOC signature.")
        return "doc"
    elif ext == ".png":
        if not file_bytes.startswith(MAGIC_SIGNATURES["png"]):
            raise ValueError("Corrupted or invalid PNG signature.")
        return "image"
    elif ext in [".jpg", ".jpeg"]:
        if not file_bytes.startswith(MAGIC_SIGNATURES["jpeg"]):
            raise ValueError("Corrupted or invalid JPEG signature.")
        return "image"

    raise ValueError(f"Unrecognized file type for '{filename}'.")

def is_tesseract_available() -> bool:
    """Checks if Tesseract OCR is installed and available."""
    if pytesseract is None:
        return False
    try:
        # Check standard default command or configured path
        _ = pytesseract.get_tesseract_version()
        return True
    except Exception:
        # Try checking common Windows paths
        for candidate in [
            r"C:\Program Files\Tesseract-OCR\tesseract.exe",
            r"C:\Program Files (x86)\Tesseract-OCR\tesseract.exe"
        ]:
            if os.path.exists(candidate):
                pytesseract.pytesseract.tesseract_cmd = candidate
                try:
                    _ = pytesseract.get_tesseract_version()
                    return True
                except Exception:
                    pass
        return False

def extract_text_from_pdf(file_bytes: bytes) -> Tuple[str, List[str]]:
    """Extracts text from PDF with direct PyMuPDF text reading and OCR fallback for scanned pages."""
    warnings = []
    text_parts = []
    tesseract_available = is_tesseract_available()

    try:
        doc = pymupdf.open(stream=file_bytes, filetype="pdf")
    except Exception as e:
        raise ValueError(f"Failed to read PDF document: {e}")

    if doc.is_encrypted:
        raise ValueError("Encrypted or password-protected PDF files cannot be processed.")

    if doc.page_count == 0:
        raise ValueError("PDF document contains no pages.")

    scanned_pages_detected = 0

    for page_num in range(doc.page_count):
        page = doc[page_num]
        direct_text = page.get_text() or ""
        clean_page_text = direct_text.strip()

        # If page has substantive text, use it
        if len(clean_page_text) >= 30:
            text_parts.append(clean_page_text)
        else:
            # Scanned or image-only page
            scanned_pages_detected += 1
            if tesseract_available:
                try:
                    pix = page.get_pixmap(dpi=200)
                    img = Image.open(io.BytesIO(pix.tobytes("png")))
                    ocr_text = pytesseract.image_to_string(img)
                    if ocr_text.strip():
                        text_parts.append(ocr_text.strip())
                except Exception as ocr_err:
                    warnings.append(f"OCR failed on page {page_num + 1}: {ocr_err}")
            else:
                warnings.append(
                    f"Page {page_num + 1} appears to be a scanned image, but Tesseract OCR is not installed. Direct text was sparse."
                )

    doc.close()
    full_text = "\n\n".join(text_parts)
    return full_text, warnings

def extract_text_from_docx(file_bytes: bytes) -> Tuple[str, List[str]]:
    """Extracts text from DOCX paragraphs and tables."""
    warnings = []
    if docx is None:
        raise RuntimeError("python-docx is not installed in the environment.")

    try:
        doc = docx.Document(io.BytesIO(file_bytes))
    except Exception as e:
        raise ValueError(f"Corrupted or invalid DOCX document: {e}")

    text_parts = []
    for p in doc.paragraphs:
        if p.text.strip():
            text_parts.append(p.text.strip())

    for table in doc.tables:
        for row in table.rows:
            row_cells = [cell.text.strip() for cell in row.cells if cell.text.strip()]
            if row_cells:
                text_parts.append(" | ".join(row_cells))

    return "\n".join(text_parts), warnings

def extract_text_from_image(file_bytes: bytes) -> Tuple[str, List[str]]:
    """Extracts text from image files (JPG, PNG) using OCR."""
    warnings = []
    if not is_tesseract_available():
        raise RuntimeError(
            "Tesseract OCR engine is not installed or not found on PATH. Image-based document extraction requires Tesseract OCR."
        )

    try:
        img = Image.open(io.BytesIO(file_bytes))
        text = pytesseract.image_to_string(img)
        return text.strip(), warnings
    except Exception as e:
        raise ValueError(f"Failed to perform OCR on image: {e}")

def extract_raw_text(file_bytes: bytes, filename: str) -> Tuple[str, List[str]]:
    """Routes document to appropriate extraction engine based on verified signature."""
    file_type = detect_file_type(file_bytes, filename)
    if file_type == "pdf":
        return extract_text_from_pdf(file_bytes)
    elif file_type == "docx":
        return extract_text_from_docx(file_bytes)
    elif file_type == "doc":
        raise ValueError(
            "Legacy binary DOC files (.doc) are not directly supported without an external converter. Please save or convert the file to DOCX or PDF format."
        )
    elif file_type == "image":
        return extract_text_from_image(file_bytes)
    else:
        raise ValueError(f"Unsupported file format: {file_type}")

# =========================================================================
# Clinical Parameter Parser & Schema Normalization
# =========================================================================

def parse_clinical_data(raw_text: str) -> Dict[str, Any]:
    """
    Parses normalized clinical text and maps findings to the Cleveland 13/18 schema.
    Returns structured results with confidence, status, units, and extraction warnings.
    """
    warnings = []
    extracted: Dict[str, Any] = {}
    field_metadata: Dict[str, Dict[str, Any]] = {}

    # Normalize whitespace (preserve newlines for table/line structure)
    text = re.sub(r"[ \t]+", " ", raw_text)

    def _clean_snippet(raw_val: str) -> str:
        return re.sub(r"\s+", " ", raw_val).strip()

    # 1. Patient Name (supports "Patient: X", "Patient Name: X", or table layout "Patient name\nX")
    name_match = re.search(
        r"(?:\b(?:patient\s*name|pt\s*name)\b\s*(?:[:\-]\s*|\r?\n\s*)|\bpatient\b\s*[:\-]\s*)([A-Za-z][A-Za-z\.\,\'\-\(\) ]{1,60})",
        text,
        re.IGNORECASE,
    )
    if name_match:
        val = name_match.group(1).splitlines()[0].strip()
        val = re.split(r"\b(?:age|gender|sex|dob|date|patient\s*id|id)\b", val, flags=re.IGNORECASE)[0].strip()
        if len(val) >= 2 and not re.search(r"^(?:report|hospital|clinic|doctor|date|age|male|female|recorded\s*value|field|id)$", val, re.IGNORECASE):
            extracted["patientName"] = val
            field_metadata["patientName"] = {"raw": val, "status": "extracted", "confidence": "high"}

    if "patientName" not in extracted or not extracted["patientName"]:
        name_match2 = re.search(r"\bName\b\s*[:\-]\s*([A-Za-z][A-Za-z\.\,\'\-\(\) ]{1,60})", text)
        if name_match2:
            val = name_match2.group(1).splitlines()[0].strip()
            val = re.split(r"\b(?:age|gender|sex|dob|date|patient\s*id)\b", val, flags=re.IGNORECASE)[0].strip()
            if len(val) >= 2:
                extracted["patientName"] = val
                field_metadata["patientName"] = {"raw": val, "status": "extracted", "confidence": "medium"}
            else:
                extracted["patientName"] = None
                field_metadata["patientName"] = {"raw": None, "status": "missing", "confidence": "none"}
        else:
            extracted["patientName"] = None
            field_metadata["patientName"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 2. Age (require word boundary so "Page 1" never matches "age 1")
    age_match = re.search(r"\b(?:age|patient\s*age)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-\/]|\r?\n)?\s*(\d{1,3})\s*(?:years?|yrs?|yo\b)?", text, re.IGNORECASE)
    if not age_match:
        age_match = re.search(r"\b(\d{1,3})\s*(?:years?\s*old|yrs?\s*old|y\.?o\.?)\b", text, re.IGNORECASE)
    if age_match:
        age_val = float(age_match.group(1))
        if 1 <= age_val <= 120:
            extracted["age"] = age_val
            field_metadata["age"] = {"raw": age_match.group(1), "status": "extracted", "confidence": "high", "unit": "years"}
        else:
            warnings.append(f"Extracted age ({age_val}) is outside plausible clinical range [1, 120]. Marked for review.")
            field_metadata["age"] = {"raw": age_match.group(1), "status": "requires_review", "confidence": "low"}
    else:
        extracted["age"] = None
        field_metadata["age"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 3. Biological Sex
    sex_match = re.search(r"\b(?:biological\s*sex|sex|gender)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-\/]|\r?\n)?\s*(male|female|m\b|f\b|1\b|0\b)", text, re.IGNORECASE)
    if not sex_match:
        if re.search(r"\b(male|gentleman|mr\.)\b", text, re.IGNORECASE):
            extracted["sex"] = 1
            field_metadata["sex"] = {"raw": "male", "status": "extracted", "confidence": "medium", "interpreted": "1 (Male)"}
        elif re.search(r"\b(female|lady|mrs\.|ms\.)\b", text, re.IGNORECASE):
            extracted["sex"] = 0
            field_metadata["sex"] = {"raw": "female", "status": "extracted", "confidence": "medium", "interpreted": "0 (Female)"}
        else:
            extracted["sex"] = None
            field_metadata["sex"] = {"raw": None, "status": "missing", "confidence": "none"}
    else:
        sex_token = sex_match.group(1).lower()
        if sex_token in ["male", "m", "1"]:
            extracted["sex"] = 1
            field_metadata["sex"] = {"raw": sex_match.group(1), "status": "extracted", "confidence": "high", "interpreted": "1 (Male)"}
        else:
            extracted["sex"] = 0
            field_metadata["sex"] = {"raw": sex_match.group(1), "status": "extracted", "confidence": "high", "interpreted": "0 (Female)"}

    # 4. Chest Pain Type (cp: 1=typical angina, 2=atypical angina, 3=non-anginal pain, 4=asymptomatic)
    cp_match = re.search(r"\b(?:chest\s*pain(?:\s*type)?|angina(?:\s*type)?|precordial\s*pain|cp)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*([A-Za-z0-9\s\-\:\(\)]+)", text, re.IGNORECASE)
    if cp_match:
        cp_raw = _clean_snippet(cp_match.group(1).splitlines()[0])
        cp_snippet = cp_raw.lower()
        if "atypical angina" in cp_snippet or "type 2" in cp_snippet or "atypical" in cp_snippet or re.match(r"^2\b", cp_snippet):
            extracted["cp"] = 2
            field_metadata["cp"] = {"raw": cp_raw[:40], "status": "extracted", "confidence": "high", "interpreted": "2: Atypical Angina"}
        elif "non-anginal" in cp_snippet or "non anginal" in cp_snippet or "type 3" in cp_snippet or re.match(r"^3\b", cp_snippet):
            extracted["cp"] = 3
            field_metadata["cp"] = {"raw": cp_raw[:40], "status": "extracted", "confidence": "high", "interpreted": "3: Non-Anginal Pain"}
        elif "asymptomatic" in cp_snippet or "type 4" in cp_snippet or "none" in cp_snippet or "silent" in cp_snippet or re.match(r"^4\b", cp_snippet):
            extracted["cp"] = 4
            field_metadata["cp"] = {"raw": cp_raw[:40], "status": "extracted", "confidence": "high", "interpreted": "4: Asymptomatic"}
        elif "typical angina" in cp_snippet or "type 1" in cp_snippet or "typical" in cp_snippet or re.match(r"^1\b", cp_snippet):
            extracted["cp"] = 1
            field_metadata["cp"] = {"raw": cp_raw[:40], "status": "extracted", "confidence": "high", "interpreted": "1: Typical Angina"}
    if "cp" not in extracted:
        if re.search(r"\basymptomatic(?:\s*chest\s*pain)?\b", text, re.IGNORECASE):
            extracted["cp"] = 4
            field_metadata["cp"] = {"raw": "asymptomatic", "status": "extracted", "confidence": "medium", "interpreted": "4: Asymptomatic"}
        elif re.search(r"\batypical\s*angina\b", text, re.IGNORECASE):
            extracted["cp"] = 2
            field_metadata["cp"] = {"raw": "atypical angina", "status": "extracted", "confidence": "medium", "interpreted": "2: Atypical Angina"}
        elif re.search(r"\bnon-?anginal\s*pain\b", text, re.IGNORECASE):
            extracted["cp"] = 3
            field_metadata["cp"] = {"raw": "non-anginal", "status": "extracted", "confidence": "medium", "interpreted": "3: Non-Anginal Pain"}
        elif re.search(r"\btypical\s*angina\b", text, re.IGNORECASE):
            extracted["cp"] = 1
            field_metadata["cp"] = {"raw": "typical angina", "status": "extracted", "confidence": "medium", "interpreted": "1: Typical Angina"}
        else:
            extracted["cp"] = None
            field_metadata["cp"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 5. Resting Blood Pressure (trestbps)
    bp_match = re.search(r"\b(?:resting\s*bp|blood\s*pressure|resting\s*blood\s*pressure|admission\s*resting\s*bp|trestbps|b\.?p\.?)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*(\d{2,3})(?:\s*[\/\-]\s*\d{2,3})?\s*(?:mm\s*hg)?", text, re.IGNORECASE)
    if bp_match:
        sys_bp = float(bp_match.group(1))
        if 50 <= sys_bp <= 300:
            extracted["trestbps"] = sys_bp
            field_metadata["trestbps"] = {"raw": _clean_snippet(bp_match.group(0)), "status": "extracted", "confidence": "high", "unit": "mm Hg"}
        else:
            warnings.append(f"Resting BP ({sys_bp}) is outside typical clinical bounds [50, 300]. Marked for review.")
            field_metadata["trestbps"] = {"raw": _clean_snippet(bp_match.group(0)), "status": "requires_review", "confidence": "low"}
    else:
        bp_match2 = re.search(r"\b(\d{2,3})\s*\/\s*(\d{2,3})\s*(?:mm\s*hg)?\b", text, re.IGNORECASE)
        if bp_match2:
            sys_bp = float(bp_match2.group(1))
            if 70 <= sys_bp <= 240:
                extracted["trestbps"] = sys_bp
                field_metadata["trestbps"] = {"raw": bp_match2.group(0), "status": "extracted", "confidence": "medium", "unit": "mm Hg"}
        if "trestbps" not in extracted:
            extracted["trestbps"] = None
            field_metadata["trestbps"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 6. Serum Cholesterol (chol)
    chol_match = re.search(r"\b(?:total\s*(?:serum\s*)?cholesterol|serum\s*cholesterol|cholesterol|chol)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*(\d+(?:\.\d+)?)\s*(mg\s*\/\s*d[lL]|mmol\s*\/\s*[lL])?", text, re.IGNORECASE)
    if chol_match:
        val_str = chol_match.group(1)
        unit_str = (chol_match.group(2) or "").lower().replace(" ", "")
        val_num = float(val_str)

        if "mmol" in unit_str or (val_num < 15 and unit_str == ""):
            converted = round(val_num * 38.67, 1)
            extracted["chol"] = converted
            field_metadata["chol"] = {
                "raw": f"{val_str} {unit_str}".strip(),
                "status": "requires_review",
                "confidence": "medium",
                "unit": "mg/dl (converted from mmol/L)",
                "conversionNote": f"Converted from {val_num} mmol/L to {converted} mg/dl (* 38.67). Please verify."
            }
            warnings.append(f"Cholesterol was converted from mmol/L to mg/dl ({converted} mg/dl). Please confirm.")
        else:
            if 50 <= val_num <= 700:
                extracted["chol"] = val_num
                field_metadata["chol"] = {"raw": f"{val_str} mg/dl", "status": "extracted", "confidence": "high", "unit": "mg/dl"}
            else:
                warnings.append(f"Cholesterol value ({val_num}) outside expected range [50, 700]. Marked for review.")
                field_metadata["chol"] = {"raw": val_str, "status": "requires_review", "confidence": "low"}
    else:
        extracted["chol"] = None
        field_metadata["chol"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 7. Fasting Blood Sugar > 120 (fbs: 1=true, 0=false)
    fbs_match = re.search(r"\b(?:fasting\s*blood\s*sugar|fasting\s*glucose|fasting\s*plasma\s*glucose|fbs)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*(\d+(?:\.\d+)?)\s*(mg\s*\/\s*d[lL]|mmol\s*\/\s*[lL])?", text, re.IGNORECASE)
    if fbs_match:
        val_str = fbs_match.group(1)
        unit_str = (fbs_match.group(2) or "").lower().replace(" ", "")
        fbs_num = float(val_str)
        if fbs_num in (0.0, 1.0) and unit_str == "":
            is_high = int(fbs_num)
            field_metadata["fbs"] = {
                "raw": val_str,
                "status": "extracted",
                "confidence": "high",
                "interpreted": f"{is_high} ({'FBS > 120 mg/dl' if is_high == 1 else 'Normal <= 120 mg/dl'})"
            }
            extracted["fbs"] = is_high
        elif "mmol" in unit_str or (fbs_num < 20 and unit_str == ""):
            is_high = 1 if fbs_num > 6.66 else 0
            field_metadata["fbs"] = {
                "raw": f"{val_str} {unit_str}".strip(),
                "status": "extracted",
                "confidence": "high",
                "interpreted": f"{is_high} ({'FBS > 120 mg/dl' if is_high == 1 else 'Normal <= 120 mg/dl'})",
                "note": f"Fasting glucose {fbs_num} mmol/L mapped to {is_high}"
            }
            extracted["fbs"] = is_high
        else:
            is_high = 1 if fbs_num > 120 else 0
            field_metadata["fbs"] = {
                "raw": f"{val_str} mg/dl",
                "status": "extracted",
                "confidence": "high",
                "interpreted": f"{is_high} ({'FBS > 120 mg/dl' if is_high == 1 else 'Normal <= 120 mg/dl'})"
            }
            extracted["fbs"] = is_high
    else:
        if re.search(r"\bfasting\s*(?:blood\s*)?sugar\s*[:\-]?\s*(?:elevated|high|diabetes)\b", text, re.IGNORECASE):
            extracted["fbs"] = 1
            field_metadata["fbs"] = {"raw": "high/elevated", "status": "extracted", "confidence": "medium", "interpreted": "1 (Elevated > 120)"}
        elif re.search(r"\bfasting\s*(?:blood\s*)?sugar\s*[:\-]?\s*(?:normal|within\s*limits)\b", text, re.IGNORECASE):
            extracted["fbs"] = 0
            field_metadata["fbs"] = {"raw": "normal", "status": "extracted", "confidence": "medium", "interpreted": "0 (Normal <= 120)"}
        else:
            extracted["fbs"] = None
            field_metadata["fbs"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 8. Resting ECG (restecg: 0=normal, 1=ST-T abnormality, 2=LV hypertrophy)
    ecg_match = re.search(r"\b(?:resting\s*(?:e[ck]g|electrocardiogram)|restecg)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*([A-Za-z0-9\s\-\:\,]+)", text, re.IGNORECASE)
    ecg_raw = _clean_snippet(ecg_match.group(1).splitlines()[0]) if ecg_match else ""
    ecg_snippet = ecg_raw.lower()
    if "left ventricular hypertrophy" in ecg_snippet or "lvh" in ecg_snippet or "hypertrophy" in ecg_snippet or "estes" in ecg_snippet or re.match(r"^2\b", ecg_snippet):
        extracted["restecg"] = 2
        field_metadata["restecg"] = {"raw": ecg_raw or "LVH", "status": "extracted", "confidence": "high", "interpreted": "2: LV Hypertrophy"}
    elif "st-t" in ecg_snippet or "st depression" in ecg_snippet or "t wave inversion" in ecg_snippet or "abnormality" in ecg_snippet or re.match(r"^1\b", ecg_snippet):
        extracted["restecg"] = 1
        field_metadata["restecg"] = {"raw": ecg_raw or "ST-T abnormality", "status": "extracted", "confidence": "high", "interpreted": "1: ST-T Wave Abnormality"}
    elif "normal" in ecg_snippet or "unremarkable" in ecg_snippet or "within normal limits" in ecg_snippet or "wnl" in ecg_snippet or re.match(r"^0\b", ecg_snippet):
        extracted["restecg"] = 0
        field_metadata["restecg"] = {"raw": ecg_raw or "normal", "status": "extracted", "confidence": "high", "interpreted": "0: Normal"}
    else:
        if re.search(r"\bleft\s*ventricular\s*hypertrophy\b|\bLVH\b", text, re.IGNORECASE):
            extracted["restecg"] = 2
            field_metadata["restecg"] = {"raw": "LVH in text", "status": "extracted", "confidence": "medium", "interpreted": "2: LV Hypertrophy"}
        elif re.search(r"\bST-T\s*wave\s*abnormality\b|\bT-wave\s*inversion\b", text, re.IGNORECASE):
            extracted["restecg"] = 1
            field_metadata["restecg"] = {"raw": "ST-T wave abnormality", "status": "extracted", "confidence": "medium", "interpreted": "1: ST-T Wave Abnormality"}
        elif re.search(r"\bECG\s*[:\-]?\s*Normal\b|\bEKG\s*[:\-]?\s*Normal\b", text, re.IGNORECASE):
            extracted["restecg"] = 0
            field_metadata["restecg"] = {"raw": "Normal ECG", "status": "extracted", "confidence": "medium", "interpreted": "0: Normal"}
        else:
            extracted["restecg"] = None
            field_metadata["restecg"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 9. Maximum Heart Rate (thalach)
    hr_match = re.search(r"\b(?:max(?:imum)?\s*heart\s*rate(?:\s*achieved)?|peak\s*(?:heart\s*rate|h\.?r\.?)|max\s*(?:heart\s*rate|h\.?r\.?)|thalach)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*(\d{2,3})\s*(?:bpm|beats\s*per\s*minute)?", text, re.IGNORECASE)
    if hr_match:
        hr_val = float(hr_match.group(1))
        if 40 <= hr_val <= 260:
            extracted["thalach"] = hr_val
            field_metadata["thalach"] = {"raw": f"{hr_val} bpm", "status": "extracted", "confidence": "high", "unit": "bpm"}
        else:
            warnings.append(f"Max heart rate ({hr_val}) outside plausible range [40, 260]. Marked for review.")
            field_metadata["thalach"] = {"raw": hr_match.group(1), "status": "requires_review", "confidence": "low"}
    else:
        extracted["thalach"] = None
        field_metadata["thalach"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 10. Exercise-Induced Angina (exang: 1=yes, 0=no)
    exang_match = re.search(r"\b(?:exercise[- ]induced\s*angina|exercise\s*angina|exang)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*(?:(0|1)\s*[:\-]?\s*)?(yes|no|positive|negative|present|absent|true|false|0\b|1\b)?", text, re.IGNORECASE)
    if exang_match and (exang_match.group(1) is not None or exang_match.group(2) is not None):
        code_tok = exang_match.group(1)
        word_tok = (exang_match.group(2) or "").lower()
        if word_tok in ["yes", "positive", "present", "true", "1"] or code_tok == "1":
            is_yes = 1
        elif word_tok in ["no", "negative", "absent", "false", "0"] or code_tok == "0":
            is_yes = 0
        else:
            is_yes = None
        if is_yes is not None:
            extracted["exang"] = is_yes
            raw_ex = _clean_snippet(f"{code_tok or ''} {exang_match.group(2) or ''}")
            field_metadata["exang"] = {"raw": raw_ex, "status": "extracted", "confidence": "high", "interpreted": f"{is_yes} ({'Yes' if is_yes == 1 else 'No'})"}
    if "exang" not in extracted:
        extracted["exang"] = None
        field_metadata["exang"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 11. ST Depression (oldpeak)
    oldpeak_match = re.search(r"\b(?:st\s*(?:segment\s*)?depression|oldpeak)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*(\d+(?:\.\d+)?)\s*(?:mm)?", text, re.IGNORECASE)
    if oldpeak_match:
        op_val = float(oldpeak_match.group(1))
        if 0.0 <= op_val <= 12.0:
            extracted["oldpeak"] = op_val
            field_metadata["oldpeak"] = {"raw": f"{op_val} mm", "status": "extracted", "confidence": "high", "unit": "mm"}
        else:
            warnings.append(f"ST depression ({op_val}) outside standard bounds [0.0, 12.0]. Marked for review.")
            field_metadata["oldpeak"] = {"raw": oldpeak_match.group(1), "status": "requires_review", "confidence": "low"}
    else:
        extracted["oldpeak"] = None
        field_metadata["oldpeak"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 12. ST Segment Slope (slope: 1=upsloping, 2=flat, 3=downsloping)
    slope_match = re.search(r"\b(?:peak\s*(?:exercise\s*)?st\s*(?:segment\s*)?slope|slope\s*of\s*peak[^:\n\r]*|st\s*slope|slope)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*([A-Za-z0-9\s\:\(\)\-]+)", text, re.IGNORECASE)
    slope_raw = _clean_snippet(slope_match.group(1).splitlines()[0]) if slope_match else ""
    slope_snippet = slope_raw.lower()
    if "flat" in slope_snippet or "horizontal" in slope_snippet or "type 2" in slope_snippet or re.match(r"^2\b", slope_snippet):
        extracted["slope"] = 2
        field_metadata["slope"] = {"raw": slope_raw or "flat", "status": "extracted", "confidence": "high", "interpreted": "2: Flat"}
    elif "downsloping" in slope_snippet or "type 3" in slope_snippet or re.match(r"^3\b", slope_snippet):
        extracted["slope"] = 3
        field_metadata["slope"] = {"raw": slope_raw or "downsloping", "status": "extracted", "confidence": "high", "interpreted": "3: Downsloping"}
    elif "upsloping" in slope_snippet or "type 1" in slope_snippet or re.search(r"\bup\b", slope_snippet) or re.match(r"^1\b", slope_snippet):
        extracted["slope"] = 1
        field_metadata["slope"] = {"raw": slope_raw or "upsloping", "status": "extracted", "confidence": "high", "interpreted": "1: Upsloping"}
    else:
        if re.search(r"\bupsloping\s*ST\b", text, re.IGNORECASE):
            extracted["slope"] = 1
            field_metadata["slope"] = {"raw": "upsloping ST", "status": "extracted", "confidence": "medium", "interpreted": "1: Upsloping"}
        elif re.search(r"\bflat\s*ST\b|\bhorizontal\s*ST\b", text, re.IGNORECASE):
            extracted["slope"] = 2
            field_metadata["slope"] = {"raw": "flat ST", "status": "extracted", "confidence": "medium", "interpreted": "2: Flat"}
        elif re.search(r"\bdownsloping\s*ST\b", text, re.IGNORECASE):
            extracted["slope"] = 3
            field_metadata["slope"] = {"raw": "downsloping ST", "status": "extracted", "confidence": "medium", "interpreted": "3: Downsloping"}
        else:
            extracted["slope"] = None
            field_metadata["slope"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 13. Number of Major Fluoroscopy Vessels (ca: 0, 1, 2, 3, or '?')
    ca_match = re.search(r"\b(?:(?:fluoroscopy\s*)?(?:major\s*)?vessels(?:\s*colored[^:\n\r]*)?|fluoroscopy[^:\n\r]*|ca)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*([0-3]|\?)", text, re.IGNORECASE)
    if ca_match:
        ca_val = str(ca_match.group(1)).strip()
        extracted["ca"] = ca_val
        field_metadata["ca"] = {"raw": ca_val, "status": "extracted", "confidence": "high", "interpreted": f"{ca_val} vessels"}
    else:
        extracted["ca"] = None
        field_metadata["ca"] = {"raw": None, "status": "missing", "confidence": "none"}

    # 14. Thallium Defect (thal: 3=normal, 6=fixed defect, 7=reversible defect, or '?')
    thal_match = re.search(r"\b(?:thallium(?:\s*(?:scintigraphy|stress\s*test|heart\s*defect|defect))?|thal(?:\s*defect)?)\b\s*(?:\([^)\n]*\)\s*)?(?:[:\-]|\r?\n)?\s*([A-Za-z0-9\s\:\?\(\)\-]+)", text, re.IGNORECASE)
    thal_raw = _clean_snippet(thal_match.group(1).splitlines()[0]) if thal_match else ""
    thal_snippet = thal_raw.lower()
    if "reversible defect" in thal_snippet or "reversible" in thal_snippet or "type 7" in thal_snippet or re.match(r"^7\b", thal_snippet):
        extracted["thal"] = "7"
        field_metadata["thal"] = {"raw": thal_raw or "reversible defect", "status": "extracted", "confidence": "high", "interpreted": "7: Reversible Defect"}
    elif "fixed defect" in thal_snippet or "fixed" in thal_snippet or "type 6" in thal_snippet or re.match(r"^6\b", thal_snippet):
        extracted["thal"] = "6"
        field_metadata["thal"] = {"raw": thal_raw or "fixed defect", "status": "extracted", "confidence": "high", "interpreted": "6: Fixed Defect"}
    elif "normal" in thal_snippet or "type 3" in thal_snippet or re.match(r"^3\b", thal_snippet):
        extracted["thal"] = "3"
        field_metadata["thal"] = {"raw": thal_raw or "normal", "status": "extracted", "confidence": "high", "interpreted": "3: Normal"}
    elif "?" in thal_snippet or "unknown" in thal_snippet:
        extracted["thal"] = "?"
        field_metadata["thal"] = {"raw": thal_raw or "unknown", "status": "extracted", "confidence": "medium", "interpreted": "Unknown (?)"}
    else:
        if re.search(r"\breversible\s*defect\b", text, re.IGNORECASE):
            extracted["thal"] = "7"
            field_metadata["thal"] = {"raw": "reversible defect in text", "status": "extracted", "confidence": "medium", "interpreted": "7: Reversible Defect"}
        elif re.search(r"\bfixed\s*defect\b", text, re.IGNORECASE):
            extracted["thal"] = "6"
            field_metadata["thal"] = {"raw": "fixed defect in text", "status": "extracted", "confidence": "medium", "interpreted": "6: Fixed Defect"}
        elif re.search(r"\bthallium\s*[:\-]?\s*normal\b", text, re.IGNORECASE):
            extracted["thal"] = "3"
            field_metadata["thal"] = {"raw": "normal in text", "status": "extracted", "confidence": "medium", "interpreted": "3: Normal"}
        else:
            extracted["thal"] = None
            field_metadata["thal"] = {"raw": None, "status": "missing", "confidence": "none"}

    # Compile missing fields list (excluding patientName which is optional/manual)
    clinical_required = ["age", "sex", "cp", "trestbps", "chol", "fbs", "restecg", "thalach", "exang", "oldpeak", "slope", "ca", "thal"]
    missing_fields = [f for f in clinical_required if extracted.get(f) is None]

    total_fields = len(clinical_required)
    found_count = total_fields - len(missing_fields)
    completion_rate = round((found_count / total_fields) * 100.0, 1)

    return {
        "extractedValues": extracted,
        "fieldMetadata": field_metadata,
        "missingFields": missing_fields,
        "completionRate": completion_rate,
        "warnings": warnings,
        "rawTextLength": len(raw_text),
        "isReadyForInference": len(missing_fields) == 0
    }
