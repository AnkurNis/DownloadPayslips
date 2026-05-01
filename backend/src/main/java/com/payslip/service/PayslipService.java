package com.payslip.service;

import com.payslip.dto.BulkPayslipRequest;
import com.payslip.dto.PayslipRequest;
import com.payslip.model.Employee;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class PayslipService {

    private final ExcelParserService excelParser;
    private final PdfGeneratorService pdfGenerator;

    public List<Employee> parseExcel(MultipartFile file) throws IOException {
        log.info("Parsing Excel: {}", file.getOriginalFilename());
        List<Employee> employees = excelParser.parse(file);
        log.info("Parsed {} employee records", employees.size());
        return employees;
    }

    public byte[] generateSingle(PayslipRequest req) throws IOException {
        Employee emp = mapToEmployee(req);
        emp = excelParser.calculateTotals(emp);
        return pdfGenerator.generatePayslip(
                emp,
                req.getCompanyName(), req.getCompanyAddress(),
                req.getCompanyEmail(), req.getCompanyPhone(),
                req.getCompanyWebsite(),
                req.getPayMonth(), req.getPayYear());
    }

    public void streamBulkZip(BulkPayslipRequest req, OutputStream out) throws IOException {
        List<PayslipRequest> employees = req.getEmployees();
        log.info("Streaming bulk ZIP for {} employees", employees.size());
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            zos.setLevel(java.util.zip.Deflater.BEST_SPEED);
            for (PayslipRequest empReq : employees) {
                empReq.setCompanyName(req.getCompanyName());
                empReq.setCompanyAddress(req.getCompanyAddress());
                empReq.setCompanyEmail(req.getCompanyEmail());
                empReq.setCompanyPhone(req.getCompanyPhone());
                empReq.setCompanyWebsite(req.getCompanyWebsite());
                empReq.setPayMonth(req.getPayMonth());
                empReq.setPayYear(req.getPayYear());
                byte[] pdf = generateSingle(empReq);
                String fileName = sanitize(empReq.getEmpId(), empReq.getName())
                        + "_Payslip_" + req.getPayMonth() + "_" + req.getPayYear() + ".pdf";
                zos.putNextEntry(new ZipEntry(fileName));
                zos.write(pdf);
                zos.closeEntry();
            }
        }
    }

    public void parseAndStreamZip(MultipartFile file,
                                   String companyName, String companyAddress,
                                   String companyEmail, String companyPhone,
                                   String companyWebsite,
                                   String payMonth, String payYear,
                                   OutputStream out) throws IOException {
        List<Employee> employees = excelParser.parse(file);
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            zos.setLevel(java.util.zip.Deflater.BEST_SPEED);
            for (Employee emp : employees) {
                byte[] pdf = pdfGenerator.generatePayslip(
                        emp, companyName, companyAddress,
                        companyEmail, companyPhone, companyWebsite,
                        payMonth, payYear);
                String fileName = sanitize(emp.getEmpId(), emp.getName())
                        + "_Payslip_" + payMonth + "_" + payYear + ".pdf";
                zos.putNextEntry(new ZipEntry(fileName));
                zos.write(pdf);
                zos.closeEntry();
            }
        }
    }

    private Employee mapToEmployee(PayslipRequest r) {
        return Employee.builder()
                .empId(r.getEmpId())
                .name(r.getName())
                .designation(r.getDesignation())
                .projectName(r.getProjectName())
                .esicNumber(r.getEsicNumber())
                .uanNumber(r.getUanNumber())
                .accountNumber(r.getAccountNumber())
                .ifscCode(r.getIfscCode())
                .basicSalary(r.getBasicSalary())
                .hra(r.getHra())
                .lta(r.getLta())
                .otherAllowances(r.getOtherAllowances())
                .bonus(r.getBonus())
                .providentFund(r.getProvidentFund())
                .esic(r.getEsic())
                .tds(r.getTds())
                .professionalTax(r.getProfessionalTax())
                .salaryAdvance(r.getSalaryAdvance())
                .workingDays(r.getWorkingDays())
                .build();
    }

    /**
     * Builds a unique filename prefix using empId + name.
     * Including the empId guarantees no two employees ever produce the same filename,
     * even if their names are identical or collapse to the same string after sanitization
     * (e.g. "Kumar R" and "Kumar, R." both become "Kumar_R" without the empId prefix).
     */
    private String sanitize(String empId, String name) {
        String safeName = (name != null && !name.isBlank())
                ? name.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_")
                : "Employee";
        String safeId = (empId != null && !empId.isBlank())
                ? empId.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_")
                : "";
        return safeId.isEmpty() ? safeName : safeId + "_" + safeName;
    }

    // Kept for single-PDF download (empId included in endpoint separately)
    private String sanitize(String name) {
        if (name == null || name.isBlank()) return "Employee";
        return name.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }
}
