import React from 'react';
import { MONTHS, COMPANY_DEFAULTS } from '../utils/helpers';
import styles from './CompanyStep.module.css';

export default function CompanyStep({ company, onChange, onBack, onNext }) {
  const set = (field) => (e) => onChange({ ...company, [field]: e.target.value });

  // Generate year options: current year ± 2
  const currentYear = new Date().getFullYear();
  const years = [currentYear - 1, currentYear, currentYear + 1];

  return (
    <div className={styles.card}>
      <h2 className={styles.title}>Select Pay Period</h2>
      <p className={styles.sub}>Choose the month and year for this payslip batch</p>

      {/* Hardcoded company preview */}
      <div className={styles.companyPreview}>
        <div className={styles.previewHeader}>
          <span className={styles.previewIcon}>🏢</span>
          <span className={styles.previewLabel}>Company Details (fixed)</span>
        </div>
        <div className={styles.previewGrid}>
          <div className={styles.previewItem}>
            <span className={styles.previewKey}>Name</span>
            <span className={styles.previewVal}>{COMPANY_DEFAULTS.companyName}</span>
          </div>
          <div className={styles.previewItem}>
            <span className={styles.previewKey}>Address</span>
            <span className={styles.previewVal}>{COMPANY_DEFAULTS.companyAddress}</span>
          </div>
          <div className={styles.previewItem}>
            <span className={styles.previewKey}>Email</span>
            <span className={styles.previewVal}>{COMPANY_DEFAULTS.companyEmail}</span>
          </div>
          <div className={styles.previewItem}>
            <span className={styles.previewKey}>Phone</span>
            <span className={styles.previewVal}>{COMPANY_DEFAULTS.companyPhone}</span>
          </div>
          <div className={styles.previewItem}>
            <span className={styles.previewKey}>Website</span>
            <span className={styles.previewVal}>{COMPANY_DEFAULTS.companyWebsite}</span>
          </div>
        </div>
      </div>

      {/* Month + Year selectors */}
      <div className={styles.periodRow}>
        <div className={styles.group}>
          <label>Pay Month</label>
          <select value={company.payMonth} onChange={set('payMonth')}>
            {MONTHS.map((m) => <option key={m}>{m}</option>)}
          </select>
        </div>
        <div className={styles.group}>
          <label>Pay Year</label>
          <select value={company.payYear} onChange={set('payYear')}>
            {years.map((y) => (
              <option key={y} value={String(y)}>{y}</option>
            ))}
          </select>
        </div>
      </div>

      <div className={styles.actions}>
        <button className={styles.btnOutline} onClick={onBack}>← Back</button>
        <button className={styles.btnAccent} onClick={onNext}>Continue →</button>
      </div>
    </div>
  );
}
