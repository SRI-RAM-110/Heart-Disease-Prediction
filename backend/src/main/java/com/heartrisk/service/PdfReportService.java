package com.heartrisk.service;

import com.heartrisk.entity.ClinicalInputs;
import com.heartrisk.entity.Prediction;
import com.lowagie.text.*;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
public class PdfReportService {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    public byte[] generatePredictionReport(Prediction prediction) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 40, 48);

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter w, Document d) {
                    ColumnText.showTextAligned(
                            w.getDirectContent(),
                            Element.ALIGN_CENTER,
                            new Phrase("Heart Disease Prediction System  |  Report ID: " + prediction.getId() + "  |  Page " + w.getPageNumber(), footerFont),
                            (d.left() + d.right()) / 2,
                            d.bottom() - 18,
                            0
                    );
                }
            });
            document.open();

            // Colors
            Color primaryColor = new Color(24, 76, 120); // Medical Navy
            Color headerBg = new Color(240, 244, 248);
            Color dangerColor = new Color(180, 40, 40);
            Color successColor = new Color(30, 130, 60);
            Color lightGray = new Color(248, 249, 250);

            // Fonts
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, primaryColor);
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font sectionTitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, primaryColor);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
            Font regularFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
            Font smallFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);
            Font resultFont = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD,
                    14,
                    prediction.getPrediction() == 1 ? dangerColor : successColor
            );

            // 1. Header Banner
            Paragraph title = new Paragraph("HEART DISEASE PREDICTION REPORT", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            Paragraph subtitle = new Paragraph("Machine Learning-Based Prediction of Heart Disease Using Patient Health Data", subtitleFont);
            subtitle.setAlignment(Element.ALIGN_CENTER);
            subtitle.setSpacingAfter(15);
            document.add(subtitle);

            // Metadata Bar
            PdfPTable metaTable = new PdfPTable(2);
            metaTable.setWidthPercentage(100);
            metaTable.setSpacingAfter(10);

            String srcInfo = "Report ID: " + prediction.getId();
            if (prediction.getSourceFilename() != null && !prediction.getSourceFilename().isBlank()) {
                srcInfo += " | Source Doc: " + prediction.getSourceFilename();
            }
            PdfPCell c1 = new PdfPCell(new Phrase(srcInfo, smallFont));
            c1.setBorder(Rectangle.NO_BORDER);
            metaTable.addCell(c1);

            PdfPCell c2 = new PdfPCell(new Phrase("Generated: " + DATE_FORMATTER.format(prediction.getCreatedAt()), smallFont));
            c2.setHorizontalAlignment(Element.ALIGN_RIGHT);
            c2.setBorder(Rectangle.NO_BORDER);
            metaTable.addCell(c2);

            document.add(metaTable);

            if ("MEDICAL_REPORT".equals(prediction.getSourceType())) {
                PdfPTable srcTable = new PdfPTable(1);
                srcTable.setWidthPercentage(100);
                srcTable.setSpacingAfter(12);

                PdfPCell srcCell = new PdfPCell();
                srcCell.setBackgroundColor(new Color(238, 246, 255)); // Soft blue
                srcCell.setBorderColor(new Color(180, 210, 245));
                srcCell.setPadding(6);

                Paragraph srcTitle = new Paragraph("SOURCE & VERIFICATION STATUS: MEDICAL REPORT REVIEWED & CONFIRMED", boldFont);
                srcCell.addElement(srcTitle);

                String srcDesc = "Parameters were extracted from document '" +
                        (prediction.getSourceFilename() != null ? prediction.getSourceFilename() : "Uploaded Medical Report") +
                        "' and reviewed/verified by the user prior to AI model inference.";
                if (prediction.getExtractionWarnings() != null && !prediction.getExtractionWarnings().isBlank()) {
                    srcDesc += "\nExtraction Notes: " + prediction.getExtractionWarnings();
                }
                Paragraph srcText = new Paragraph(srcDesc, smallFont);
                srcCell.addElement(srcText);

                srcTable.addCell(srcCell);
                document.add(srcTable);
            }

            // 2. Patient Identification Section
            document.add(new Paragraph("1. Patient Identification & Verification", sectionTitleFont));
            ClinicalInputs inputs = prediction.getClinicalInputs() != null ? prediction.getClinicalInputs() : new ClinicalInputs();
            Map<String, Map<String, Object>> meta = prediction.getExtractionMetadata();

            PdfPTable patientTable = new PdfPTable(4);
            patientTable.setWidthPercentage(100);
            patientTable.setSpacingBefore(6);
            patientTable.setSpacingAfter(14);

            addCell(patientTable, "Patient Name / ID:", boldFont, headerBg);
            addCell(patientTable, prediction.getPatientName(), regularFont, Color.WHITE);
            addCell(patientTable, "Verification Status:", boldFont, headerBg);
            addCell(patientTable, "MEDICAL_REPORT".equals(prediction.getSourceType()) ? "Reviewed & Confirmed" : "Manual Entry", regularFont, Color.WHITE);

            addCell(patientTable, "Source Type:", boldFont, headerBg);
            addCell(patientTable, prediction.getSourceType() != null ? prediction.getSourceType() : "MANUAL", regularFont, Color.WHITE);
            addCell(patientTable, "Source Document:", boldFont, headerBg);
            addCell(patientTable, prediction.getSourceFilename() != null ? prediction.getSourceFilename() : "N/A", regularFont, Color.WHITE);

            document.add(patientTable);

            // 3. All 13 Cleveland Model Features (Extracted vs Normalized)
            document.add(new Paragraph("2. Extracted Clinical Parameters & 13 Cleveland Model Features", sectionTitleFont));

            PdfPTable clinicalTable = new PdfPTable(new float[]{2.4f, 1.8f, 1.1f, 2.3f, 1.7f});
            clinicalTable.setWidthPercentage(100);
            clinicalTable.setSpacingBefore(6);
            clinicalTable.setSpacingAfter(14);

            Font tableHdrFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.BLACK);
            Font tableBodyFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);

            addCell(clinicalTable, "Feature (Code)", tableHdrFont, headerBg);
            addCell(clinicalTable, "Original Extracted", tableHdrFont, headerBg);
            addCell(clinicalTable, "Model Value", tableHdrFont, headerBg);
            addCell(clinicalTable, "Clinical Description / Unit", tableHdrFont, headerBg);
            addCell(clinicalTable, "Status / Confidence", tableHdrFont, headerBg);

            addFeatureRow(clinicalTable, meta, "age", "Age (age)",
                    formatInt(inputs.getAge()),
                    formatInt(inputs.getAge()) + " years",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "sex", "Biological Sex (sex)",
                    String.valueOf(inputs.getSex()),
                    inputs.getSex() != null && inputs.getSex() == 1 ? "1 = Male" : "0 = Female",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "cp", "Chest Pain Type (cp)",
                    String.valueOf(inputs.getCp()),
                    getCpDescription(inputs.getCp()),
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "trestbps", "Resting BP (trestbps)",
                    formatInt(inputs.getTrestbps()),
                    formatInt(inputs.getTrestbps()) + " mm Hg",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "chol", "Total Cholesterol (chol)",
                    formatInt(inputs.getChol()),
                    formatInt(inputs.getChol()) + " mg/dL",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "fbs", "Fasting Blood Sugar (fbs)",
                    String.valueOf(inputs.getFbs()),
                    inputs.getFbs() != null && inputs.getFbs() == 1 ? "1 = > 120 mg/dL" : "0 = <= 120 mg/dL",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "restecg", "Resting ECG (restecg)",
                    String.valueOf(inputs.getRestecg()),
                    getRestecgDescription(inputs.getRestecg()),
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "thalach", "Max Heart Rate (thalach)",
                    formatInt(inputs.getThalach()),
                    formatInt(inputs.getThalach()) + " bpm",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "exang", "Exercise Angina (exang)",
                    String.valueOf(inputs.getExang()),
                    inputs.getExang() != null && inputs.getExang() == 1 ? "1 = Yes" : "0 = No",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "oldpeak", "ST Depression (oldpeak)",
                    inputs.getOldpeak() != null ? String.format("%.1f", inputs.getOldpeak()) : "N/A",
                    (inputs.getOldpeak() != null ? String.format("%.1f", inputs.getOldpeak()) : "N/A") + " mm",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "slope", "ST Segment Slope (slope)",
                    String.valueOf(inputs.getSlope()),
                    getSlopeDescription(inputs.getSlope()),
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "ca", "Fluoroscopy Vessels (ca)",
                    String.valueOf(inputs.getCa()),
                    String.valueOf(inputs.getCa()) + " major vessel(s)",
                    tableBodyFont);
            addFeatureRow(clinicalTable, meta, "thal", "Thallium Scan (thal)",
                    String.valueOf(inputs.getThal()),
                    getThalDescription(inputs.getThal()),
                    tableBodyFont);

            document.add(clinicalTable);

            // 4. ML Prediction Result Section
            document.add(new Paragraph("3. Machine Learning Prediction Results", sectionTitleFont));

            PdfPTable resultTable = new PdfPTable(2);
            resultTable.setWidthPercentage(100);
            resultTable.setSpacingBefore(6);
            resultTable.setSpacingAfter(15);

            PdfPCell resHeaderCell = new PdfPCell(new Phrase("PRIMARY ML PREDICTION", boldFont));
            resHeaderCell.setBackgroundColor(headerBg);
            resHeaderCell.setColspan(2);
            resHeaderCell.setPadding(6);
            resultTable.addCell(resHeaderCell);

            PdfPCell predCell = new PdfPCell();
            predCell.setPadding(10);
            predCell.setBackgroundColor(lightGray);
            predCell.addElement(new Paragraph("Risk Classification:", boldFont));
            predCell.addElement(new Paragraph(prediction.getLabel().toUpperCase(), resultFont));
            resultTable.addCell(predCell);

            PdfPCell probCell = new PdfPCell();
            probCell.setPadding(10);
            probCell.setBackgroundColor(lightGray);
            probCell.addElement(new Paragraph("Estimated Probability:", boldFont));
            String probText = prediction.getProbability() != null
                    ? String.format("%.1f%% (%s)", prediction.getProbability() * 100, prediction.getRiskLevel())
                    : "N/A";
            probCell.addElement(new Paragraph(probText, resultFont));
            resultTable.addCell(probCell);

            addCell(resultTable, "Model Architecture:", boldFont, headerBg);
            addCell(resultTable, prediction.getModelName() + " (v" + prediction.getModelVersion() + ")", regularFont, Color.WHITE);

            addCell(resultTable, "Model Validation:", boldFont, headerBg);
            addCell(resultTable, "Tuned Gradient Boosting (5-Fold CV: 80.11%; Decision Threshold: 0.50)", regularFont, Color.WHITE);

            document.add(resultTable);

            // 5. Medical Disclaimer Section
            PdfPTable discTable = new PdfPTable(1);
            discTable.setWidthPercentage(100);
            discTable.setSpacingBefore(10);

            PdfPCell discCell = new PdfPCell();
            discCell.setBackgroundColor(new Color(255, 250, 240)); // Warm warning background
            discCell.setPadding(8);
            discCell.setBorderColor(new Color(230, 200, 150));

            Paragraph discTitle = new Paragraph("CLINICAL DECISION-SUPPORT NOTICE & DISCLAIMER", boldFont);
            discTitle.setAlignment(Element.ALIGN_CENTER);
            discCell.addElement(discTitle);

            Paragraph discText = new Paragraph(
                    "This report provides a machine-learning prediction based on statistical patterns learned from the UCI Cleveland Heart Disease dataset. " +
                    "This software is designed for educational, research, and clinical decision-support purposes only. " +
                    "It does NOT constitute an independent medical diagnosis. Clinical findings must be interpreted and verified by a licensed healthcare professional.",
                    smallFont
            );
            discText.setSpacingBefore(4);
            discCell.addElement(discText);

            discTable.addCell(discCell);
            document.add(discTable);

            document.close();
            return baos.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF report: " + e.getMessage(), e);
        }
    }

    private void addFeatureRow(PdfPTable table, Map<String, Map<String, Object>> meta, String key,
            String featureLabel, String modelValue, String description, Font font) {
        Map<String, Object> fieldMeta = (meta != null) ? meta.get(key) : null;
        String rawExtracted = "Manual Input";
        String statusText = "Manual Input";
        if (fieldMeta != null) {
            Object rawObj = fieldMeta.get("raw");
            rawExtracted = (rawObj != null && !String.valueOf(rawObj).isBlank()) ? String.valueOf(rawObj) : "Missing in doc";
            Object stObj = fieldMeta.get("status");
            Object confObj = fieldMeta.get("confidence");
            boolean edited = Boolean.TRUE.equals(fieldMeta.get("manuallyEdited"));
            if (edited) {
                statusText = "Manually Corrected";
            } else if ("missing".equals(String.valueOf(stObj))) {
                statusText = "Missing -> Manual";
            } else {
                statusText = "Extracted (" + (confObj != null ? confObj : "high") + ")";
            }
        }
        addCell(table, featureLabel, font, Color.WHITE);
        addCell(table, rawExtracted, font, Color.WHITE);
        addCell(table, modelValue, font, Color.WHITE);
        addCell(table, description, font, Color.WHITE);
        addCell(table, statusText, font, Color.WHITE);
    }

    private String formatInt(Double val) {
        return val != null ? String.format("%.0f", val) : "N/A";
    }

    private void addCell(PdfPTable table, String text, Font font, Color bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bgColor);
        cell.setPadding(5);
        cell.setBorderColor(Color.LIGHT_GRAY);
        table.addCell(cell);
    }

    private String getCpDescription(Integer cp) {
        if (cp == null) return "N/A";
        return switch (cp) {
            case 1 -> "1: Typical Angina";
            case 2 -> "2: Atypical Angina";
            case 3 -> "3: Non-Anginal Pain";
            case 4 -> "4: Asymptomatic (High Risk)";
            default -> String.valueOf(cp);
        };
    }

    private String getRestecgDescription(Integer restecg) {
        if (restecg == null) return "N/A";
        return switch (restecg) {
            case 0 -> "0: Normal";
            case 1 -> "1: ST-T Wave Abnormality";
            case 2 -> "2: Left Ventricular Hypertrophy";
            default -> String.valueOf(restecg);
        };
    }

    private String getSlopeDescription(Integer slope) {
        if (slope == null) return "N/A";
        return switch (slope) {
            case 1 -> "1: Upsloping";
            case 2 -> "2: Flat";
            case 3 -> "3: Downsloping";
            default -> String.valueOf(slope);
        };
    }

    private String getThalDescription(String thal) {
        if (thal == null) return "N/A";
        return switch (thal) {
            case "3" -> "3: Normal";
            case "6" -> "6: Fixed Defect";
            case "7" -> "7: Reversible Defect";
            case "?" -> "Unknown";
            default -> thal;
        };
    }
}
