package com.payslip.dto;

import lombok.Data;

@Data
public class PayslipRequest {

    // ── Employee Info ────────────────────────────────────────────────────────
    private String empId;
    private String name;
    private String designation;
    private String projectName;
    private String esicNumber;
    private String uanNumber;
    private String accountNumber;
    private String ifscCode;
    private String email;

    // ── Earnings ─────────────────────────────────────────────────────────────
    private double basicSalary;
    private double hra;
    private double lta;
    private double otherAllowances;
    private double bonus;

    // ── Deductions ────────────────────────────────────────────────────────────
    private double providentFund;
    private double esic;
    private double tds;
    private double professionalTax;
    private double salaryAdvance;

    // ── Work Info ─────────────────────────────────────────────────────────────
    private int workingDays;

    // ── Company / Pay Period ──────────────────────────────────────────────────
    private String companyName;
    private String companyAddress;
    private String companyEmail;
    private String companyPhone;
    private String companyWebsite;
    private String payMonth;
    private String payYear;
}
