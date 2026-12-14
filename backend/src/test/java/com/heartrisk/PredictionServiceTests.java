package com.heartrisk;

import com.heartrisk.dto.FlaskPredictResponse;
import com.heartrisk.dto.PredictionRequest;
import com.heartrisk.dto.PredictionResponse;
import com.heartrisk.entity.Prediction;
import com.heartrisk.service.FlaskMlClient;
import com.heartrisk.service.PdfReportService;
import com.heartrisk.service.PredictionService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;

@SpringBootTest
@ActiveProfiles("test")
class PredictionServiceTests {

    @Autowired
    private PredictionService predictionService;

    @Autowired
    private PdfReportService pdfReportService;

    @MockBean
    private FlaskMlClient flaskMlClient;

    @Test
    void testGuestPredictionAndPdfGeneration() {
        FlaskPredictResponse mockFlaskResp = FlaskPredictResponse.builder()
                .prediction(1)
                .label("Heart Disease Detected")
                .probability(0.925)
                .riskLevel("High Risk")
                .model("Gradient Boosting")
                .modelVersion("1.0")
                .featureImportance(Collections.emptyList())
                .build();

        Mockito.when(flaskMlClient.predict(any())).thenReturn(mockFlaskResp);

        PredictionRequest request = PredictionRequest.builder()
                .patientName("Jane Doe")
                .age(58.0)
                .sex(1)
                .cp(4)
                .trestbps(140.0)
                .chol(260.0)
                .fbs(0)
                .restecg(1)
                .thalach(130.0)
                .exang(1)
                .oldpeak(2.4)
                .slope(2)
                .ca("2")
                .thal("7")
                .saveToHistory(false)
                .build();

        PredictionResponse response = predictionService.predict(request);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertNotNull(response.getGuestAccessToken(), "Guest prediction creation must return a guestAccessToken");
        assertEquals("Jane Doe", response.getPatientName());
        assertEquals(1, response.getPrediction());
        assertEquals("Heart Disease Detected", response.getLabel());
        assertEquals("High Risk", response.getRiskLevel());
        assertEquals(0.925, response.getProbability());

        // Unauthorized guest access without token must be rejected
        assertThrows(com.heartrisk.exception.UnauthorizedException.class, () ->
                predictionService.getPredictionEntityById(response.getId(), null, false, null));
        assertThrows(com.heartrisk.exception.UnauthorizedException.class, () ->
                predictionService.getPredictionEntityById(response.getId(), null, false, "invalid-token"));

        // Authorized guest access with valid token succeeds
        Prediction entity = predictionService.getPredictionEntityById(response.getId(), null, false, response.getGuestAccessToken());
        byte[] pdfBytes = pdfReportService.generatePredictionReport(entity);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500, "PDF report should have non-trivial content");
        // PDF magic byte check: %PDF
        assertEquals('%', (char) pdfBytes[0]);
        assertEquals('P', (char) pdfBytes[1]);
        assertEquals('D', (char) pdfBytes[2]);
        assertEquals('F', (char) pdfBytes[3]);

        // Verify guest prediction has TTL set (expiresAt != null)
        assertNotNull(entity.getExpiresAt(), "Guest predictions must have an expiresAt TTL timestamp");
    }

    @Test
    void testPredictionOwnershipAndAuthorization() {
        FlaskPredictResponse mockFlaskResp = FlaskPredictResponse.builder()
                .prediction(0)
                .label("No Heart Disease Detected")
                .probability(0.12)
                .riskLevel("Low Risk")
                .model("Gradient Boosting")
                .modelVersion("1.0")
                .featureImportance(Collections.emptyList())
                .build();

        Mockito.when(flaskMlClient.predict(any())).thenReturn(mockFlaskResp);

        PredictionRequest request = PredictionRequest.builder()
                .patientName("Auth Patient")
                .age(45.0)
                .sex(0)
                .cp(2)
                .trestbps(120.0)
                .chol(200.0)
                .fbs(0)
                .restecg(0)
                .thalach(160.0)
                .exang(0)
                .oldpeak(0.1)
                .slope(1)
                .ca("0")
                .thal("3")
                .saveToHistory(true)
                .build();

        PredictionResponse response = predictionService.predict(request);
        String predId = response.getId();

        // Claiming without a valid guest token must be rejected
        assertThrows(com.heartrisk.exception.UnauthorizedException.class, () -> {
            predictionService.savePredictionToAccount(predId, "user-100", "wrong-token");
        });

        // Simulate claiming/saving to user-100 with valid guest token
        predictionService.savePredictionToAccount(predId, "user-100", response.getGuestAccessToken());

        // Owner (user-100) should access successfully
        Prediction ownerEntity = predictionService.getPredictionEntityById(predId, "user-100", false);
        assertNotNull(ownerEntity);
        assertEquals("user-100", ownerEntity.getUserId());
        assertNull(ownerEntity.getExpiresAt(), "Saved predictions must not have an expiration timestamp");

        // Admin should access successfully
        Prediction adminEntity = predictionService.getPredictionEntityById(predId, "admin-user", true);
        assertNotNull(adminEntity);

        // Third-party user (user-999) should be denied with UnauthorizedException
        assertThrows(com.heartrisk.exception.UnauthorizedException.class, () -> {
            predictionService.getPredictionEntityById(predId, "user-999", false);
        });

        // Unauthenticated access to registered prediction should be denied
        assertThrows(com.heartrisk.exception.UnauthorizedException.class, () -> {
            predictionService.getPredictionEntityById(predId, null, false);
        });
    }

    @Test
    void testExtractReportDelegationAndValidation() {
        com.heartrisk.dto.ReportExtractionResponse mockExtracted = com.heartrisk.dto.ReportExtractionResponse.builder()
                .status("SUCCESS")
                .filename("patient_report.pdf")
                .fileSizeBytes(12345L)
                .extractedValues(java.util.Map.of("age", 55, "trestbps", 130))
                .missingFields(java.util.List.of("chol", "thalach"))
                .isReadyForInference(false)
                .build();

        Mockito.when(flaskMlClient.extractReport(any())).thenReturn(mockExtracted);

        org.springframework.mock.web.MockMultipartFile mockFile = new org.springframework.mock.web.MockMultipartFile(
                "file",
                "patient_report.pdf",
                "application/pdf",
                "%PDF-1.4 dummy".getBytes()
        );

        com.heartrisk.dto.ReportExtractionResponse response = predictionService.extractMedicalReport(mockFile);
        assertNotNull(response);
        assertEquals("SUCCESS", response.getStatus());
        assertEquals("patient_report.pdf", response.getFilename());
        assertEquals(55, response.getExtractedValues().get("age"));
        assertTrue(response.getMissingFields().contains("chol"));
    }

    @Test
    void testMedicalReportPredictionWithMetadataInPdf() {
        FlaskPredictResponse mockFlaskResp = FlaskPredictResponse.builder()
                .prediction(1)
                .label("Heart Disease Detected")
                .probability(0.88)
                .riskLevel("High Risk")
                .model("Gradient Boosting")
                .modelVersion("1.0")
                .featureImportance(Collections.emptyList())
                .build();

        Mockito.when(flaskMlClient.predict(any())).thenReturn(mockFlaskResp);

        PredictionRequest request = PredictionRequest.builder()
                .patientName("Extracted Patient")
                .age(61.0)
                .sex(1)
                .cp(3)
                .trestbps(135.0)
                .chol(240.0)
                .fbs(1)
                .restecg(0)
                .thalach(145.0)
                .exang(0)
                .oldpeak(1.2)
                .slope(2)
                .ca("1")
                .thal("3")
                .sourceType("MEDICAL_REPORT")
                .sourceFilename("lab_report_scan.pdf")
                .extractionWarnings("Cholesterol verified manually")
                .saveToHistory(false)
                .build();

        PredictionResponse response = predictionService.predict(request);
        assertNotNull(response);
        assertEquals("MEDICAL_REPORT", response.getSourceType());
        assertEquals("lab_report_scan.pdf", response.getSourceFilename());
        assertEquals("Cholesterol verified manually", response.getExtractionWarnings());

        Prediction entity = predictionService.getPredictionEntityById(response.getId(), null, false, response.getGuestAccessToken());

        byte[] pdfBytes = pdfReportService.generatePredictionReport(entity);
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);
    }
}

