import React from 'react';
import { fmt } from '../utils/helpers';
import styles from './PreviewStep.module.css';

export default function PreviewStep({ employees, onBack, onGenerate, generating }) {
  const totalEarnings   = employees.reduce((s, e) => s + (e.totalEarnings   || 0), 0);
  const totalNet        = employees.reduce((s, e) => s + (e.netPay          || 0), 0);
  const totalDeductions = employees.reduce((s, e) => s + (e.totalDeductions || 0), 0);

  // Action buttons — reused at both top and bottom
  const ActionButtons = () => (
    <div className={styles.actions}>
      <button className={styles.btnOutline} onClick={onBack} disabled={generating}>
        ← Back
      </button>
      <button className={styles.btnAccent} onClick={onGenerate} disabled={generating}>
        {generating ? '⏳ Generating…' : `⚡ Generate ${employees.length} Payslips`}
      </button>
    </div>
  );

  return (
    <div className={styles.card}>

      {/* Header row with title + buttons at the TOP */}
      <div className={styles.topBar}>
        <div>
          <h2 className={styles.title}>Data Preview</h2>
          <p className={styles.sub}>
            Review all {employees.length} records before generating payslips
          </p>
        </div>
        <ActionButtons />
      </div>

      {/* Stats */}
      <div className={styles.stats}>
        <div className={styles.stat}>
          <div className={styles.statNum}>{employees.length}</div>
          <div className={styles.statLabel}>Employees</div>
        </div>
        <div className={styles.stat}>
          <div className={styles.statNum}>₹{fmt(totalEarnings)}</div>
          <div className={styles.statLabel}>Total Earnings</div>
        </div>
        <div className={styles.stat}>
          <div className={styles.statNum}>₹{fmt(totalDeductions)}</div>
          <div className={styles.statLabel}>Total Deductions</div>
        </div>
        <div className={styles.stat}>
          <div className={`${styles.statNum} ${styles.accent}`}>₹{fmt(totalNet)}</div>
          <div className={styles.statLabel}>Total Net Pay</div>
        </div>
      </div>

      {/* Table */}
      <div className={styles.tableWrap}>
        <table className={styles.table}>
          <thead>
            <tr>
              <th>Emp ID</th>
              <th>Name</th>
              <th>Designation</th>
              <th>Project</th>
              <th>Working Days</th>
              <th>Total Earnings</th>
              <th>Total Deductions</th>
              <th>Net Pay</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {employees.map((e, i) => {
              const ok = e.name && e.totalEarnings > 0;
              return (
                <tr key={i}>
                  <td>{e.empId || '—'}</td>
                  <td><strong>{e.name || 'Unknown'}</strong></td>
                  <td>{e.designation || '—'}</td>
                  <td>{e.projectName || '—'}</td>
                  <td>{e.workingDays || 0}</td>
                  <td>₹{fmt(e.totalEarnings)}</td>
                  <td>₹{fmt(e.totalDeductions)}</td>
                  <td><strong>₹{fmt(e.netPay)}</strong></td>
                  <td>
                    <span className={`${styles.badge} ${ok ? styles.ok : styles.warn}`}>
                      {ok ? 'Ready' : 'Check'}
                    </span>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Buttons also at the bottom for convenience */}
      <ActionButtons />
    </div>
  );
}
