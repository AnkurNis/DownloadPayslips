package com.payslip.dto;

import lombok.Data;
import java.util.List;

/**
 * Wraps company info + a list of employees for bulk PDF/ZIP generation.
 * No data from this request is stored anywhere.
 */
@Data
public class BulkPayslipRequest {
    private String companyName;
    private String companyAddress;
    private String companyEmail;
    private String companyPhone;
    private String companyWebsite;
    private String payMonth;
    private String payYear;
    private List<PayslipRequest> employees;
}
