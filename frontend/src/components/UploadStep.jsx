import React, { useRef, useState } from 'react';
import toast from 'react-hot-toast';
import { parseExcel } from '../services/api';
import styles from './UploadStep.module.css';

export default function UploadStep({ onParsed }) {
  const inputRef = useRef();
  const [dragging, setDragging] = useState(false);
  const [loading, setLoading] = useState(false);

  const processFile = async (file) => {
    if (!file) return;
    const ext = file.name.split('.').pop().toLowerCase();
    if (!['xlsx', 'xls'].includes(ext)) {
      toast.error('Only .xlsx and .xls files are supported');
      return;
    }
    setLoading(true);
    try {
      const employees = await parseExcel(file);
      toast.success(`Loaded ${employees.length} employees`);
      onParsed(employees, file);
    } catch (err) {
      toast.error('Failed to parse file. Check the format.');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const onDrop = (e) => {
    e.preventDefault();
    setDragging(false);
    processFile(e.dataTransfer.files[0]);
  };

  return (
    <div className={styles.card}>
      <h2 className={styles.title}>Upload Employee Payroll Data</h2>
      <p className={styles.sub}>Upload your Excel file with employee salary details</p>

      <div className={styles.tip}>
        <span>💡</span>
        <span>
          Use the <strong>Download Template</strong> button in the header to get the
          correct Excel format before uploading.
        </span>
      </div>

      <div
        className={`${styles.zone} ${dragging ? styles.drag : ''} ${loading ? styles.loading : ''}`}
        onClick={() => !loading && inputRef.current.click()}
        onDragOver={(e) => { e.preventDefault(); setDragging(true); }}
        onDragLeave={() => setDragging(false)}
        onDrop={onDrop}
      >
        <input
          ref={inputRef}
          type="file"
          accept=".xlsx,.xls"
          style={{ display: 'none' }}
          onChange={(e) => processFile(e.target.files[0])}
        />
        <div className={styles.icon}>{loading ? '⏳' : '📊'}</div>
        <div className={styles.zoneTitle}>
          {loading ? 'Parsing your file…' : 'Drop your Excel file here'}
        </div>
        <div className={styles.zoneSub}>
          {loading ? 'Please wait' : 'or click to browse — .xlsx, .xls supported'}
        </div>
      </div>
    </div>
  );
}
