package com.payslip.dto;

import lombok.Data;
import java.util.List;

/**
 * Request DTO for sending payslips via email.
 * Contains company/period info + list of employees (each with an email field).
 */
@Data
public class BulkEmailRequest {
    private String companyName;
    private String companyAddress;
    private String companyEmail;
    private String companyPhone;
    private String companyWebsite;
    private String payMonth;
    private String payYear;
    private List<PayslipRequest> employees;
}
