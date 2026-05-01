package com.payslip.service;

import com.payslip.model.Employee;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.extern.slf4j.Slf4j;

/**
 * Parses employee payroll data from an Excel (.xlsx) file.
 *
 * Column matching strategy:
 *  - Headers are matched case-insensitively with spaces, dots, hyphens stripped.
 *  - When two columns could match the same field (e.g. "ESIC No." and "ESIC"),
 *    the MORE SPECIFIC key is matched first (longer/more descriptive wins).
 *  - Duplicate rows (same empId + name) are detected and skipped with a warning.
 */
@Slf4j
@Service
public class ExcelParserService {

    private final DataFormatter dataFormatter = new DataFormatter();

    public List<Employee> parse(MultipartFile file) throws IOException {
        List<Employee> employees = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new IllegalArgumentException("Excel file has no header row.");
            }

            // Build two maps:
            //   colMap        → normalized key   → column index  (for flexible matching)
            //   rawHeaderMap  → column index      → original raw header text
            Map<String, Integer> colMap       = new HashMap<>();
            Map<Integer, String> rawHeaderMap = new HashMap<>();

            for (Cell cell : headerRow) {
                String raw = dataFormatter.formatCellValue(cell).trim();
                if (!raw.isEmpty()) {
                    String key = normalize(raw);
                    colMap.put(key, cell.getColumnIndex());
                    rawHeaderMap.put(cell.getColumnIndex(), raw);
                }
            }

            log.info("Detected {} header columns: {}", colMap.size(), rawHeaderMap.values());

            // Identify the ESIC deduction column explicitly by scanning headers.
            // This resolves the ambiguity when "ESIC No." and "ESIC" both exist:
            //   - "ESIC No." / "ESIC Number" / "ESIC No"  → esicNumber (17-digit ID string)
            //   - "ESIC" alone / "ESIC Amount" / "ESIC Deduction" → esic deduction (numeric)
            Integer esicDeductionColIdx  = null;
            Integer esicNumberColIdx     = null;

            for (Map.Entry<Integer, String> entry : rawHeaderMap.entrySet()) {
                String raw = entry.getValue().trim();
                String lower = raw.toLowerCase();
                // "ESIC No", "ESIC No.", "ESIC Number", "ESIC Num" → number field
                if (lower.matches("esic\\s*(no\\.?|number|num|#).*")) {
                    esicNumberColIdx = entry.getKey();
                    log.info("ESIC Number column detected at index {} (header: '{}')", entry.getKey(), raw);
                }
                // "ESIC" alone, "ESIC Amount", "ESIC Deduction", "ESIC(D)" → deduction field
                else if (lower.matches("esic(\\s*(amount|deduction|ded|amt|\\(d\\)))?")) {
                    esicDeductionColIdx = entry.getKey();
                    log.info("ESIC Deduction column detected at index {} (header: '{}')", entry.getKey(), raw);
                }
            }

            // Deduplication: track empId+name combos already processed
            Set<String> seen = new LinkedHashSet<>();
            int loaded = 0, skipped = 0;

            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isRowEmpty(row)) continue;

                // Skip repeated header rows (happens when two Excel exports are pasted together)
                String firstCell = dataFormatter.formatCellValue(row.getCell(0)).trim().toLowerCase();
                if (isHeaderLike(firstCell)) {
                    log.warn("Skipping repeated header at row {}", i + 1);
                    continue;
                }

                Employee emp = Employee.builder()
                        // ── Employee Info ──────────────────────────────────────
                        .empId(getString(row, colMap,         "empid", "employeeid", "id", "empno"))
                        .name(getString(row, colMap,          "name", "employeename", "fullname"))
                        .designation(getString(row, colMap,   "designation", "position", "jobtitle", "role"))
                        .projectName(getString(row, colMap,   "projectname", "project"))
                        .uanNumber(getString(row, colMap,     "uannumber", "uan", "uanno"))
                        .accountNumber(getString(row, colMap, "accountnumber", "accountno", "bankaccount", "account", "acno"))
                        .ifscCode(getString(row, colMap,      "ifsccode", "ifsc"))
                        .email(getString(row, colMap,         "email", "emailid", "emailaddress", "mail"))
                        // ESIC Number — use explicit column index if found, else fallback
                        .esicNumber(esicNumberColIdx != null
                                ? getCellString(row, esicNumberColIdx)
                                : getString(row, colMap, "esicnumber", "esicno", "esicnum"))
                        // ── Earnings ────────────────────────────────────────────
                        .basicSalary(getDouble(row, colMap,     "basicsalary", "basic", "basepay"))
                        .hra(getDouble(row, colMap,              "hra", "houserentallowance", "houserent"))
                        .lta(getDouble(row, colMap,              "lta", "leavetravel", "leavetravelallowance"))
                        .otherAllowances(getDouble(row, colMap,  "otherallowances", "otherallow", "other"))
                        .bonus(getDouble(row, colMap,            "bonus", "performancepay", "performance", "incentive"))
                        // ── Deductions ──────────────────────────────────────────
                        .providentFund(getDouble(row, colMap,   "providentfund", "pf", "epf"))
                        // ESIC deduction — use explicit column index if found, else fallback
                        .esic(esicDeductionColIdx != null
                                ? getCellDouble(row, esicDeductionColIdx)
                                : getDouble(row, colMap, "esicdeduction", "esicamt", "esicamount", "esic", "esi"))
                        .tds(getDouble(row, colMap,             "tds", "incometax", "tax"))
                        .professionalTax(getDouble(row, colMap, "professionaltax", "ptax", "pt"))
                        .salaryAdvance(getDouble(row, colMap,   "salaryadvance", "advance", "saladv"))
                        .workingDays(getInt(row, colMap,        "workingdays", "dayspaid", "daysworked", "days"))
                        .build();

                // Dedup check
                String dedupKey = normalize(
                        (emp.getEmpId() != null ? emp.getEmpId() : "") + "|" +
                        (emp.getName()  != null ? emp.getName()  : ""));

                if (!seen.add(dedupKey)) {
                    log.warn("Duplicate row skipped at row {} — EmpId: '{}', Name: '{}'",
                            i + 1, emp.getEmpId(), emp.getName());
                    skipped++;
                    continue;
                }

                emp = calculateTotals(emp);
                employees.add(emp);
                loaded++;
            }

            log.info("Parse complete — {} employees loaded, {} duplicates skipped", loaded, skipped);
        }

        return employees;
    }

    public Employee calculateTotals(Employee e) {
        double earnings =
                e.getBasicSalary() + e.getHra() + e.getLta()
                + e.getOtherAllowances() + e.getBonus();
        double deductions =
                e.getProvidentFund() + e.getEsic() + e.getTds()
                + e.getProfessionalTax() + e.getSalaryAdvance();
        e.setTotalEarnings(round(earnings));
        e.setTotalDeductions(round(deductions));
        e.setNetPay(round(earnings - deductions));
        return e;
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Normalizes a header string for flexible matching:
     * lowercase + remove spaces, dots, hyphens, underscores, slashes.
     */
    private String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase().replaceAll("[\\s_.\\-/]", "");
    }

    private boolean isHeaderLike(String s) {
        return s.equals("emp id") || s.equals("empid") || s.equals("employee id")
                || s.equals("name") || s.equals("sl no") || s.equals("slno")
                || s.equals("s.no") || s.equals("sno");
    }

    /** Read a cell value as a trimmed String using DataFormatter (no deprecated setCellType). */
    private String getString(Row row, Map<String, Integer> colMap, String... keys) {
        for (String key : keys) {
            Integer idx = colMap.get(key);
            if (idx != null) {
                String val = getCellString(row, idx);
                if (!val.isEmpty()) return val;
            }
        }
        return "";
    }

    /** Read a specific cell by column index as a String. */
    private String getCellString(Row row, int colIdx) {
        Cell cell = row.getCell(colIdx);
        if (cell == null) return "";
        return dataFormatter.formatCellValue(cell).trim();
    }

    /** Read a cell value as a double. */
    private double getDouble(Row row, Map<String, Integer> colMap, String... keys) {
        for (String key : keys) {
            Integer idx = colMap.get(key);
            if (idx != null) {
                double val = getCellDouble(row, idx);
                if (val != 0.0) return val; // return first non-zero match
            }
        }
        // Second pass — return 0 from first matched column (even if value is 0)
        for (String key : keys) {
            Integer idx = colMap.get(key);
            if (idx != null) return getCellDouble(row, idx);
        }
        return 0.0;
    }

    /** Read a specific cell by column index as a double. */
    private double getCellDouble(Row row, int colIdx) {
        Cell cell = row.getCell(colIdx);
        if (cell == null) return 0.0;
        if (cell.getCellType() == CellType.NUMERIC) return cell.getNumericCellValue();
        if (cell.getCellType() == CellType.FORMULA) {
            try { return cell.getNumericCellValue(); } catch (Exception e) { return 0.0; }
        }
        if (cell.getCellType() == CellType.STRING) {
            try {
                return Double.parseDouble(cell.getStringCellValue().trim().replaceAll(",", ""));
            } catch (NumberFormatException e) { return 0.0; }
        }
        return 0.0;
    }

    private int getInt(Row row, Map<String, Integer> colMap, String... keys) {
        return (int) Math.round(getDouble(row, colMap, keys));
    }

    private boolean isRowEmpty(Row row) {
        for (Cell cell : row) {
            if (cell != null && cell.getCellType() != CellType.BLANK) {
                if (!dataFormatter.formatCellValue(cell).trim().isEmpty()) return false;
            }
        }
        return true;
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
