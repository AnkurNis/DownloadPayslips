package com.payslip.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Employee {

    // ── Employee Info ─────────────────────────────────────────────────────────
    private String empId;
    private String name;
    private String designation;
    private String projectName;
    private String esicNumber;
    private String uanNumber;
    private String accountNumber;
    private String ifscCode;
    private String email;           // for payslip email delivery

    // ── Earnings ──────────────────────────────────────────────────────────────
    private double basicSalary;
    private double hra;
    private double lta;
    private double otherAllowances; // replaces personalAllowance + cityAllowance + miscellaneous
    private double bonus;           // replaces performancePay

    // ── Deductions ────────────────────────────────────────────────────────────
    private double providentFund;
    private double esic;
    private double tds;
    private double professionalTax;
    private double salaryAdvance;

    // ── Work Info ─────────────────────────────────────────────────────────────
    private int workingDays;

    // ── Calculated ────────────────────────────────────────────────────────────
    private double totalEarnings;
    private double totalDeductions;
    private double netPay;
}
