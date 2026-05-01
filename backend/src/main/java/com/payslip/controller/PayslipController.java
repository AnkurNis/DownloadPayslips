package com.payslip.controller;

import com.payslip.dto.BulkEmailRequest;
import com.payslip.dto.BulkPayslipRequest;
import com.payslip.dto.PayslipRequest;
import com.payslip.model.Employee;
import com.payslip.service.EmailService;
import com.payslip.service.PayslipService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@RestController
@RequestMapping("/api/payslip")
@RequiredArgsConstructor
public class PayslipController {

    private final PayslipService payslipService;
    private final EmailService   emailService;

    // Dedicated thread pool for email jobs — keeps SSE alive while sending
    private final ExecutorService emailExecutor = Executors.newCachedThreadPool();

    // ── Parse ─────────────────────────────────────────────────────────────────

    @PostMapping(value = "/parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<Employee>> parseExcel(
            @RequestParam("file") MultipartFile file) {
        try {
            return ResponseEntity.ok(payslipService.parseExcel(file));
        } catch (IOException e) {
            log.error("Excel parse error", e);
            return ResponseEntity.badRequest().build();
        }
    }

    // ── Single PDF ────────────────────────────────────────────────────────────

    @PostMapping("/generate")
    public ResponseEntity<byte[]> generateSingle(@RequestBody PayslipRequest request) {
        try {
            byte[] pdf = payslipService.generateSingle(request);
            String safeId   = sanitize(request.getEmpId());
            String safeName = sanitize(request.getName());
            String filename = (safeId.isEmpty() ? safeName : safeId + "_" + safeName) + "_Payslip.pdf";
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(pdf);
        } catch (IOException e) {
            log.error("PDF generation error", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // ── Bulk ZIP (Excel multipart → streamed ZIP) ─────────────────────────────

    @PostMapping(value = "/generate-bulk-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public void generateBulkFromExcel(
            @RequestParam("file")           MultipartFile file,
            @RequestParam("companyName")    String companyName,
            @RequestParam("companyAddress") String companyAddress,
            @RequestParam("companyEmail")   String companyEmail,
            @RequestParam("companyPhone")   String companyPhone,
            @RequestParam(value = "companyWebsite", required = false, defaultValue = "") String companyWebsite,
            @RequestParam("payMonth")       String payMonth,
            @RequestParam("payYear")        String payYear,
            HttpServletResponse response) {

        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"Payslips_" + payMonth + "_" + payYear + ".zip\"");
        response.setBufferSize(0);
        try {
            payslipService.parseAndStreamZip(file, companyName, companyAddress,
                    companyEmail, companyPhone, companyWebsite, payMonth, payYear,
                    response.getOutputStream());
            response.getOutputStream().flush();
        } catch (IOException e) {
            log.error("Bulk ZIP error", e);
            if (!response.isCommitted()) response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    // ── Bulk ZIP (JSON body → streamed ZIP) ───────────────────────────────────

    @PostMapping("/generate-bulk")
    public void generateBulk(@RequestBody BulkPayslipRequest request, HttpServletResponse response) {
        response.setContentType("application/zip");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"Payslips_" + request.getPayMonth() + "_" + request.getPayYear() + ".zip\"");
        response.setBufferSize(0);
        try {
            payslipService.streamBulkZip(request, response.getOutputStream());
            response.getOutputStream().flush();
        } catch (IOException e) {
            log.error("Bulk ZIP error", e);
            if (!response.isCommitted()) response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    // ── Send emails via SSE ───────────────────────────────────────────────────

    /**
     * POST /api/payslip/send-emails
     *
     * Accepts multipart (Excel file + company params), returns text/event-stream.
     * Streams one SSE event per employee as each email completes — the browser
     * receives and processes events in real time without waiting for the full batch.
     *
     * SSE event format:
     *   event: sent\ndata: {index}:{employeeName}\n\n
     *   event: failed\ndata: {index}:{employeeName}\n\n
     *   event: skipped\ndata: {index}:{employeeName}\n\n
     *   event: done\ndata: sent:{N},skipped:{N},failed:{N}\n\n
     *
     * Fix for status not updating: response buffering disabled via
     * setBufferSize(0) on the response before the emitter is returned,
     * ensuring each event is flushed immediately to the browser.
     */
    @PostMapping(
        value    = "/send-emails",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter sendEmails(
            @RequestParam("file")           MultipartFile file,
            @RequestParam("companyName")    String companyName,
            @RequestParam("companyAddress") String companyAddress,
            @RequestParam("companyEmail")   String companyEmail,
            @RequestParam("companyPhone")   String companyPhone,
            @RequestParam(value = "companyWebsite", required = false, defaultValue = "") String companyWebsite,
            @RequestParam("payMonth")       String payMonth,
            @RequestParam("payYear")        String payYear,
            HttpServletResponse response) {

        // Disable response buffering — critical for SSE to stream immediately
        response.setBufferSize(0);
        response.setHeader("X-Accel-Buffering", "no"); // disables Nginx buffering on Railway
        response.setHeader("Cache-Control", "no-cache");

        // 10-minute timeout: 400 employees × 1s delay = ~400s minimum
        SseEmitter emitter = new SseEmitter(600_000L);

        try {
            List<Employee> employees = payslipService.parseExcel(file);
            log.info("Email job started — {} employees", employees.size());

            BulkEmailRequest req = buildEmailRequest(
                    employees, companyName, companyAddress,
                    companyEmail, companyPhone, companyWebsite, payMonth, payYear);

            // Submit to background thread — returns immediately so Tomcat
            // keeps the SSE connection open and events stream to the browser
            emailExecutor.submit(() -> emailService.sendBulkPayslips(req, emitter));

        } catch (IOException e) {
            log.error("Email setup error", e);
            try {
                emitter.send(SseEmitter.event().name("done").data("sent:0,skipped:0,failed:0"));
            } catch (IOException ignored) {}
            emitter.completeWithError(e);
        }

        return emitter;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private BulkEmailRequest buildEmailRequest(
            List<Employee> employees,
            String companyName, String companyAddress,
            String companyEmail, String companyPhone,
            String companyWebsite, String payMonth, String payYear) {

        BulkEmailRequest req = new BulkEmailRequest();
        req.setCompanyName(companyName);
        req.setCompanyAddress(companyAddress);
        req.setCompanyEmail(companyEmail);
        req.setCompanyPhone(companyPhone);
        req.setCompanyWebsite(companyWebsite);
        req.setPayMonth(payMonth);
        req.setPayYear(payYear);

        req.setEmployees(employees.stream().map(e -> {
            PayslipRequest r = new PayslipRequest();
            r.setEmpId(e.getEmpId());
            r.setName(e.getName());
            r.setDesignation(e.getDesignation());
            r.setProjectName(e.getProjectName());
            r.setEsicNumber(e.getEsicNumber());
            r.setUanNumber(e.getUanNumber());
            r.setAccountNumber(e.getAccountNumber());
            r.setIfscCode(e.getIfscCode());
            r.setEmail(e.getEmail());
            r.setBasicSalary(e.getBasicSalary());
            r.setHra(e.getHra());
            r.setLta(e.getLta());
            r.setOtherAllowances(e.getOtherAllowances());
            r.setBonus(e.getBonus());
            r.setProvidentFund(e.getProvidentFund());
            r.setEsic(e.getEsic());
            r.setTds(e.getTds());
            r.setProfessionalTax(e.getProfessionalTax());
            r.setSalaryAdvance(e.getSalaryAdvance());
            r.setWorkingDays(e.getWorkingDays());
            return r;
        }).toList());

        return req;
    }

    private String sanitize(String name) {
        if (name == null || name.isBlank()) return "Employee";
        return name.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }
}
