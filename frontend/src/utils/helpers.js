export const fmt = (n) =>
  new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 }).format(Math.round(n || 0));

export const fmtCurrency = (n) => '₹' + fmt(n);

export const sanitize = (name) =>
  (name || 'Employee').trim().replace(/[^a-zA-Z0-9_\-]/g, '_');

export const calcTotals = (emp) => {
  const totalEarnings =
    (emp.basicSalary || 0) + (emp.hra || 0) + (emp.lta || 0) +
    (emp.otherAllowances || 0) + (emp.bonus || 0);
  const totalDeductions =
    (emp.providentFund || 0) + (emp.esic || 0) + (emp.tds || 0) +
    (emp.professionalTax || 0) + (emp.salaryAdvance || 0);
  return {
    ...emp,
    totalEarnings:   Math.round(totalEarnings   * 100) / 100,
    totalDeductions: Math.round(totalDeductions * 100) / 100,
    netPay:          Math.round((totalEarnings - totalDeductions) * 100) / 100,
  };
};

export const MONTHS = [
  'January','February','March','April','May','June',
  'July','August','September','October','November','December',
];

export const EXCEL_COLUMNS = [
  'Emp ID', 'Name', 'Designation', 'Project Name',
  'ESIC Number', 'UAN Number', 'Account Number', 'IFSC Code',
  'Email',
  'Basic Salary', 'HRA', 'LTA', 'Other Allowances', 'Bonus',
  'Provident Fund', 'ESIC', 'TDS', 'Professional Tax', 'Salary Advance',
  'Working Days',
];

export const EXCEL_SAMPLE = [
  'EMP001', 'Paramasivam Deiveegan', 'AM Engineer', 'Spark Project',
  '12345678901234567', '101881365505', '50100691466138', 'HDFC0001075',
  'paramasivam@niscom.in',
  9000, 3600, 2700, 5134, 1462,
  1696, 0, 0, 200, 0,
  28,
];

// Hardcoded Niscom company details
export const COMPANY_DEFAULTS = {
  companyName:    'Niscom Tele Infra Private Limited',
  companyAddress: 'L-123, Ground Floor, Street No. 01, Mahipalpur Extension, New Delhi - 110037',
  companyEmail:   'info@niscom.in',
  companyPhone:   '+91-11-41808110',
  companyWebsite: 'www.niscom.in',
};
