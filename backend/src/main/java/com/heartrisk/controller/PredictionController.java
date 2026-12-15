package com.heartrisk.controller;

import com.heartrisk.dto.PredictionRequest;
import com.heartrisk.dto.PredictionResponse;
import com.heartrisk.entity.Prediction;
import com.heartrisk.exception.BadRequestException;
import com.heartrisk.security.SecurityUtils;
import com.heartrisk.service.PdfReportService;
import com.heartrisk.service.PredictionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/predictions")
@RequiredArgsConstructor
public class PredictionController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "patientName", "probability", "prediction", "riskLevel");

    private final PredictionService predictionService;
    private final PdfReportService pdfReportService;
    private final com.heartrisk.service.FlaskMlClient flaskMlClient;

    @PostMapping
    public ResponseEntity<PredictionResponse> createPrediction(@Valid @RequestBody PredictionRequest request) {
        PredictionResponse response = predictionService.predict(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping(value = "/upload-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<com.heartrisk.dto.ReportExtractionResponse> uploadMedicalReport(
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        com.heartrisk.dto.ReportExtractionResponse response = predictionService.extractMedicalReport(file);
        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<com.heartrisk.dto.BulkPredictionResponse> bulkPredict(
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return ResponseEntity.ok(flaskMlClient.bulkPredict(file));
    }

    @GetMapping
    public ResponseEntity<Page<PredictionResponse>> getUserPredictions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new com.heartrisk.exception.UnauthorizedException(
                        "Authentication required to view predictions"));

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new BadRequestException("Unsupported sort field: " + sortBy);
        }

        int boundedSize = Math.min(Math.max(size, 1), 100);
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(Math.max(page, 0), boundedSize, sort);

        Page<PredictionResponse> predictions = predictionService.getUserPredictions(currentUserId, search, riskLevel,
                pageable);
        return ResponseEntity.ok(predictions);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PredictionResponse> getPredictionById(
            @PathVariable String id,
            @RequestHeader(value = "X-Guest-Token", required = false) String guestTokenHeader,
            @RequestParam(value = "guestToken", required = false) String guestTokenParam) {
        String currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean isAdmin = SecurityUtils.isAdmin();
        String guestToken = (guestTokenHeader != null && !guestTokenHeader.isBlank()) ? guestTokenHeader
                : guestTokenParam;

        PredictionResponse response = predictionService.getPredictionById(id, currentUserId, isAdmin, guestToken);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/save")
    public ResponseEntity<PredictionResponse> savePredictionToAccount(
            @PathVariable String id,
            @RequestHeader(value = "X-Guest-Token", required = false) String guestTokenHeader,
            @RequestParam(value = "guestToken", required = false) String guestTokenParam) {
        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new com.heartrisk.exception.UnauthorizedException(
                        "Authentication required to save prediction to account"));

        String guestToken = (guestTokenHeader != null && !guestTokenHeader.isBlank()) ? guestTokenHeader
                : guestTokenParam;
        PredictionResponse response = predictionService.savePredictionToAccount(id, currentUserId, guestToken);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deletePrediction(@PathVariable String id) {
        String currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new com.heartrisk.exception.UnauthorizedException(
                        "Authentication required to delete prediction"));
        boolean isAdmin = SecurityUtils.isAdmin();

        predictionService.deletePrediction(id, currentUserId, isAdmin);
        return ResponseEntity.ok(Map.of("message", "Prediction deleted successfully", "id", id));
    }

    @GetMapping("/{id}/report")
    public ResponseEntity<byte[]> downloadReport(
            @PathVariable String id,
            @RequestHeader(value = "X-Guest-Token", required = false) String guestTokenHeader,
            @RequestParam(value = "guestToken", required = false) String guestTokenParam) {
        String currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean isAdmin = SecurityUtils.isAdmin();
        String guestToken = (guestTokenHeader != null && !guestTokenHeader.isBlank()) ? guestTokenHeader
                : guestTokenParam;

        Prediction prediction = predictionService.getPredictionEntityById(id, currentUserId, isAdmin, guestToken);
        byte[] pdfBytes = pdfReportService.generatePredictionReport(prediction);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename("HeartDisease_Report_" + id + ".pdf")
                        .build());
        headers.setContentLength(pdfBytes.length);

        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }
}
