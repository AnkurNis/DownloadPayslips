import React from 'react';
import * as XLSX from 'xlsx';
import { EXCEL_COLUMNS, EXCEL_SAMPLE } from '../utils/helpers';
import styles from './Header.module.css';

export default function Header() {
  const downloadTemplate = () => {
    const wb = XLSX.utils.book_new();
    const ws = XLSX.utils.aoa_to_sheet([EXCEL_COLUMNS, EXCEL_SAMPLE]);
    ws['!cols'] = EXCEL_COLUMNS.map(() => ({ wch: 22 }));
    XLSX.utils.book_append_sheet(wb, ws, 'Payroll Data');
    XLSX.writeFile(wb, 'NiscomPayroll_Template.xlsx');
  };

  return (
    <header className={styles.header}>
      <div className={styles.logo}>
        <span className={styles.dot} />
        Niscom <span className={styles.thin}>Payroll</span>
      </div>
      <button className={styles.templateBtn} onClick={downloadTemplate}>
        ⬇ Download Template
      </button>
    </header>
  );
}
