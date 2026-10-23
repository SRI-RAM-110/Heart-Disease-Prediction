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

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;

@SpringBootTest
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
        assertEquals("Jane Doe", response.getPatientName());
        assertEquals(1, response.getPrediction());
        assertEquals("Heart Disease Detected", response.getLabel());
        assertEquals("High Risk", response.getRiskLevel());
        assertEquals(0.925, response.getProbability());

        // Test PDF generation from the saved entity
        Prediction entity = predictionService.getPredictionEntityById(response.getId());
        byte[] pdfBytes = pdfReportService.generatePredictionReport(entity);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500, "PDF report should have non-trivial content");
        // PDF magic byte check: %PDF
        assertEquals('%', (char) pdfBytes[0]);
        assertEquals('P', (char) pdfBytes[1]);
        assertEquals('D', (char) pdfBytes[2]);
        assertEquals('F', (char) pdfBytes[3]);
    }
}
