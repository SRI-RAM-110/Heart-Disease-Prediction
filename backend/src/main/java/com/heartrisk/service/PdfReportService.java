package com.heartrisk.service;

import com.heartrisk.entity.ClinicalInputs;
import com.heartrisk.entity.Prediction;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class PdfReportService {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    public byte[] generatePredictionReport(Prediction prediction) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 40, 40);

        try {
            PdfWriter.getInstance(document, baos);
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

                Paragraph srcTitle = new Paragraph("SOURCE: MEDICAL REPORT INTELLIGENCE EXTRACT", boldFont);
                srcCell.addElement(srcTitle);

                String srcDesc = "Parameters were extracted from document '" +
                        (prediction.getSourceFilename() != null ? prediction.getSourceFilename() : "Uploaded Medical Report") +
                        "' and reviewed/confirmed prior to model inference.";
                if (prediction.getExtractionWarnings() != null && !prediction.getExtractionWarnings().isBlank()) {
                    srcDesc += "\nExtraction Notes: " + prediction.getExtractionWarnings();
                }
                Paragraph srcText = new Paragraph(srcDesc, smallFont);
                srcCell.addElement(srcText);

                srcTable.addCell(srcCell);
                document.add(srcTable);
            }

            // 2. Patient Demographics Section
            document.add(new Paragraph("1. Patient Demographics", sectionTitleFont));
            ClinicalInputs inputs = prediction.getClinicalInputs() != null ? prediction.getClinicalInputs() : new ClinicalInputs();

            PdfPTable patientTable = new PdfPTable(4);
            patientTable.setWidthPercentage(100);
            patientTable.setSpacingBefore(6);
            patientTable.setSpacingAfter(15);

            addCell(patientTable, "Patient Name:", boldFont, headerBg);
            addCell(patientTable, prediction.getPatientName(), regularFont, Color.WHITE);
            addCell(patientTable, "Age:", boldFont, headerBg);
            addCell(patientTable, String.format("%.0f years", inputs.getAge() != null ? inputs.getAge() : 0.0), regularFont, Color.WHITE);

            addCell(patientTable, "Biological Sex:", boldFont, headerBg);
            addCell(patientTable, inputs.getSex() != null && inputs.getSex() == 1 ? "Male" : "Female", regularFont, Color.WHITE);
            addCell(patientTable, "Chest Pain Type:", boldFont, headerBg);
            addCell(patientTable, getCpDescription(inputs.getCp()), regularFont, Color.WHITE);

            document.add(patientTable);

            // 3. Clinical Parameters Section
            document.add(new Paragraph("2. Submitted Clinical Biomarkers", sectionTitleFont));

            PdfPTable clinicalTable = new PdfPTable(4);
            clinicalTable.setWidthPercentage(100);
            clinicalTable.setSpacingBefore(6);
            clinicalTable.setSpacingAfter(15);

            addCell(clinicalTable, "Resting BP (trestbps):", boldFont, headerBg);
            addCell(clinicalTable, String.format("%.0f mm Hg", inputs.getTrestbps()), regularFont, Color.WHITE);
            addCell(clinicalTable, "Cholesterol (chol):", boldFont, headerBg);
            addCell(clinicalTable, String.format("%.0f mg/dl", inputs.getChol()), regularFont, Color.WHITE);

            addCell(clinicalTable, "Fasting Blood Sugar > 120:", boldFont, headerBg);
            addCell(clinicalTable, inputs.getFbs() != null && inputs.getFbs() == 1 ? "Yes (> 120 mg/dl)" : "No (Normal)", regularFont, Color.WHITE);
            addCell(clinicalTable, "Resting ECG:", boldFont, headerBg);
            addCell(clinicalTable, getRestecgDescription(inputs.getRestecg()), regularFont, Color.WHITE);

            addCell(clinicalTable, "Max Heart Rate (thalach):", boldFont, headerBg);
            addCell(clinicalTable, String.format("%.0f bpm", inputs.getThalach()), regularFont, Color.WHITE);
            addCell(clinicalTable, "Exercise Induced Angina:", boldFont, headerBg);
            addCell(clinicalTable, inputs.getExang() != null && inputs.getExang() == 1 ? "Yes" : "No", regularFont, Color.WHITE);

            addCell(clinicalTable, "ST Depression (oldpeak):", boldFont, headerBg);
            addCell(clinicalTable, String.format("%.1f mm", inputs.getOldpeak()), regularFont, Color.WHITE);
            addCell(clinicalTable, "ST Segment Slope:", boldFont, headerBg);
            addCell(clinicalTable, getSlopeDescription(inputs.getSlope()), regularFont, Color.WHITE);

            addCell(clinicalTable, "Fluoroscopy Vessels (ca):", boldFont, headerBg);
            addCell(clinicalTable, String.valueOf(inputs.getCa()), regularFont, Color.WHITE);
            addCell(clinicalTable, "Thallium Heart Defect:", boldFont, headerBg);
            addCell(clinicalTable, getThalDescription(inputs.getThal()), regularFont, Color.WHITE);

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
