import React from 'react';
import { fmt } from '../utils/helpers';
import companyLogo from '../assets/company-logo.jpeg';
import authorizedSig from '../assets/authorized-signature.png';
import styles from './PayslipModal.module.css';

export default function PayslipModal({ employee: e, company: co, onClose, onDownload }) {
  if (!e) return null;

  const period = `${(co.payMonth || '').toUpperCase()} ${co.payYear}`;

  const earnings = [
    ['Basic Salary',     e.basicSalary],
    ['HRA',              e.hra],
    ['LTA',              e.lta],
    ['Other Allowances', e.otherAllowances],
    ['Bonus',            e.bonus],
  ];

  const deductions = [
    ['Provident Fund',   e.providentFund],
    ['ESIC',             e.esic],
    ['TDS',              e.tds],
    ['Professional Tax', e.professionalTax],
    ['Salary Advance',   e.salaryAdvance],
  ];

  const infoRows = [
    ['Name',          e.name,          'Employee ID',  e.empId],
    ['Designation',   e.designation,   'Project Name', e.projectName],
    ['UAN No.',       e.uanNumber,     'ESIC No.',     e.esicNumber],
    ['Account No.',   e.accountNumber, 'IFSC Code',    e.ifscCode],
    ['Working Days',  `${e.workingDays || 0} Days`, '', ''],
  ];

  return (
    <div className={styles.overlay} onClick={(ev) => ev.target === ev.currentTarget && onClose()}>
      <div className={styles.modal}>

        <div className={styles.toolbar}>
          <span className={styles.toolbarTitle}>{e.name} — Payslip Preview</span>
          <div className={styles.toolbarActions}>
            <button className={styles.dlBtn} onClick={onDownload}>⬇ Download PDF</button>
            <button className={styles.closeBtn} onClick={onClose}>×</button>
          </div>
        </div>

        <div className={styles.body}>

          {/* Header */}
          <div className={styles.psHeader}>
            <div>
              <div className={styles.companyName}>{co.companyName || 'Company Name'}</div>
              <div className={styles.periodLine}>SALARY SLIP — {period}</div>
            </div>
            <img src={companyLogo} alt="logo" className={styles.logo} />
          </div>

          <div className={styles.sectionLabel}>Employee Details</div>

          <table className={styles.infoTable}>
            <tbody>
              {infoRows.map(([l1, v1, l2, v2], i) => (
                <tr key={i} className={i % 2 === 0 ? '' : styles.rowShaded}>
                  <td className={styles.infoLabel}>{l1}</td>
                  <td className={styles.infoValue}>{v1 || '-'}</td>
                  <td className={styles.infoLabel}>{l2}</td>
                  <td className={styles.infoValue}>{v2 || '-'}</td>
                </tr>
              ))}
            </tbody>
          </table>

          <div className={styles.earndedGrid}>
            {/* Earnings */}
            <div>
              <div className={styles.sectionLabel}>Earnings</div>
              <table className={styles.amtTable}>
                <thead>
                  <tr>
                    <th className={styles.colHdr}>Particulars</th>
                    <th className={`${styles.colHdr} ${styles.right}`}>Amount (INR)</th>
                  </tr>
                </thead>
                <tbody>
                  {earnings.map(([label, val], i) => (
                    <tr key={label} className={i % 2 === 0 ? '' : styles.rowShaded}>
                      <td className={styles.amtLabel}>{label}</td>
                      <td className={`${styles.amtVal} ${styles.right}`}>{fmt(val)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className={styles.totalRow}>
                    <td className={styles.totalLabel}>Total Earnings</td>
                    <td className={`${styles.totalVal} ${styles.right}`}>{fmt(e.totalEarnings)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>

            {/* Deductions */}
            <div>
              <div className={styles.sectionLabel}>Deductions</div>
              <table className={styles.amtTable}>
                <thead>
                  <tr>
                    <th className={styles.colHdr}>Particulars</th>
                    <th className={`${styles.colHdr} ${styles.right}`}>Amount (INR)</th>
                  </tr>
                </thead>
                <tbody>
                  {deductions.map(([label, val], i) => (
                    <tr key={label} className={i % 2 === 0 ? '' : styles.rowShaded}>
                      <td className={styles.amtLabel}>{label}</td>
                      <td className={`${styles.amtVal} ${styles.right}`}>{fmt(val)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className={styles.totalRow}>
                    <td className={styles.totalLabel}>Total Deductions</td>
                    <td className={`${styles.totalVal} ${styles.right}`}>{fmt(e.totalDeductions)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>
          </div>

          {/* Net Pay */}
          <div className={styles.netBar}>
            <span className={styles.netFormula}></span>
            <div className={styles.netRight}>
              <span className={styles.netLabel}>NET PAYABLE</span>
              <span className={styles.netAmount}>{fmt(e.netPay)} INR</span>
            </div>
          </div>

          {/* Signature */}
          <div className={styles.footer}>
            <div className={styles.sigBlock}>
              <img src={authorizedSig} alt="Authorized Signatory" className={styles.sigImg} />
              <div className={styles.sigLabel}>(Authorized Signatory)</div>
              <div className={styles.sigCompany}>{co.companyName}</div>
            </div>
            <div className={styles.addrBlock}>
              <div className={styles.addrName}>{co.companyName}</div>
              {co.companyAddress && <div className={styles.addrLine}>{co.companyAddress}</div>}
              {co.companyWebsite && <div className={styles.addrLine}>Web: {co.companyWebsite}</div>}
              {co.companyEmail   && <div className={styles.addrLine}>Email: {co.companyEmail}</div>}
              {co.companyPhone   && <div className={styles.addrLine}>Phone: {co.companyPhone}</div>}
            </div>
          </div>

          <div className={styles.disclaimer}>
            This is a system-generated payslip. 
          </div>
        </div>
      </div>
    </div>
  );
}
