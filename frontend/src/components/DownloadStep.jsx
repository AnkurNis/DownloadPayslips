import React, { useState } from 'react';
import toast from 'react-hot-toast';
import {
  generateSingle, generateBulkZipFromExcel,
  sendPayslipEmailsSSE, downloadBlob
} from '../services/api';
import { sanitize } from '../utils/helpers';
import PayslipModal from './PayslipModal';
import styles from './DownloadStep.module.css';

const STATUS = { IDLE:'idle', SENDING:'sending', SENT:'sent', FAILED:'failed', SKIPPED:'skipped' };

export default function DownloadStep({ employees, company, excelFile, onBack }) {
  const [preview,      setPreview]      = useState(null);
  const [dlLoading,    setDlLoading]    = useState({});
  const [zipLoading,   setZipLoading]   = useState(false);
  const [zipReceived,  setZipReceived]  = useState(0);
  const [emailLoading, setEmailLoading] = useState(false);
  const [emailStatus,  setEmailStatus]  = useState({});  // { [idx]: STATUS.* }
  const [emailSummary, setEmailSummary] = useState(null); // { sent, skipped, failed }

  const fmtBytes = (b) =>
    b < 1024 * 1024 ? `${(b / 1024).toFixed(0)} KB` : `${(b / (1024 * 1024)).toFixed(1)} MB`;

  // Count live statuses from state
  const countBy = (s) => Object.values(emailStatus).filter(v => v === s).length;

  // ── Individual download ────────────────────────────────────────────────────
  const downloadOne = async (emp, idx) => {
    setDlLoading(p => ({ ...p, [idx]: true }));
    try {
      const blob = await generateSingle({ ...emp, ...company });
      const safeId   = sanitize(emp.empId || '');
      const safeName = sanitize(emp.name  || 'Employee');
      downloadBlob(blob,
        `${safeId ? safeId + '_' : ''}${safeName}_Payslip_${company.payMonth}_${company.payYear}.pdf`);
      toast.success(`Downloaded: ${emp.name}`);
    } catch {
      toast.error(`Failed for ${emp.name}`);
    } finally {
      setDlLoading(p => ({ ...p, [idx]: false }));
    }
  };

  // ── Bulk ZIP ───────────────────────────────────────────────────────────────
  const downloadAll = async () => {
    if (!excelFile) { toast.error('Please go back and re-upload the Excel file.'); return; }
    setZipLoading(true); setZipReceived(0);
    try {
      const blob = await generateBulkZipFromExcel(
        excelFile, company, (r) => setZipReceived(r));
      downloadBlob(blob, `Payslips_${company.payMonth}_${company.payYear}.zip`);
      toast.success(`${employees.length} payslips downloaded!`);
    } catch (err) {
      toast.error('ZIP failed: ' + err.message);
    } finally {
      setZipLoading(false);
    }
  };

  // ── Email via SSE ──────────────────────────────────────────────────────────
  const sendEmails = async () => {
    if (!excelFile) { toast.error('Please go back and re-upload the Excel file.'); return; }
    const withEmail = employees.filter(e => e.email?.trim());
    if (!withEmail.length) {
      toast.error('No employees have email addresses in the Excel file.');
      return;
    }

    // Reset statuses: set to sending or skipped upfront
    const initial = {};
    employees.forEach((e, i) => {
      initial[i] = e.email?.trim() ? STATUS.SENDING : STATUS.SKIPPED;
    });
    setEmailStatus(initial);
    setEmailSummary(null);
    setEmailLoading(true);

    try {
      await sendPayslipEmailsSSE(
        excelFile,
        company,
        // onEvent — called per employee in real time
        (type, idx, name) => {
          setEmailStatus(prev => ({ ...prev, [idx]: type }));
        },
        // onDone — called once at the end
        (summary) => {
          setEmailSummary(summary);
          setEmailLoading(false);
          if (summary.failed === 0) {
            toast.success(`✅ Sent ${summary.sent} payslips`);
          } else {
            toast.error(`⚠ Sent ${summary.sent}, failed ${summary.failed}`);
          }
        }
      );
    } catch (err) {
      // Mark remaining sending as failed
      setEmailStatus(prev => {
        const updated = { ...prev };
        Object.keys(updated).forEach(i => {
          if (updated[i] === STATUS.SENDING) updated[i] = STATUS.FAILED;
        });
        return updated;
      });
      toast.error('Email error: ' + err.message);
      setEmailLoading(false);
    }
  };

  const emailCount = employees.filter(e => e.email?.trim()).length;

  return (
    <>
      <div className={styles.card}>
        {/* Header */}
        <div className={styles.cardHeader}>
          <div>
            <h2 className={styles.title}>Download Payslips</h2>
            <p className={styles.sub}>
              {employees.length} payslips ready — download!
            </p>
          </div>
          <div className={styles.headerActions}>
            <button className={styles.btnOutline} onClick={onBack}>← Back</button>
            {/* <button
              className={styles.btnEmail}
              onClick={sendEmails}
              disabled={emailLoading || emailCount === 0}
              title={emailCount === 0 ? 'No email addresses in Excel' : `Send to ${emailCount} employees`}
            >
              {emailLoading
                ? `✉ ${countBy(STATUS.SENT)} sent · ${countBy(STATUS.FAILED)} failed · ${countBy(STATUS.SENDING)} pending`
                : `✉ Email (${emailCount})`}
            </button> */}
            <button className={styles.btnZip} onClick={downloadAll} disabled={zipLoading}>
              {zipLoading
                ? `⏳ ${zipReceived > 0 ? fmtBytes(zipReceived) : 'Generating…'}`
                : '⬇ Download All ZIP'}
            </button>
          </div>
        </div>

        {/* Live stats bar while sending */}
        {emailLoading && (
          <div className={styles.liveBar}>
            <span className={styles.liveItem}>
              <span className={styles.dotSending} />
              Pending: {countBy(STATUS.SENDING)}
            </span>
            <span className={styles.liveItem}>
              <span className={styles.dotSent} />
              Sent: {countBy(STATUS.SENT)}
            </span>
            <span className={styles.liveItem}>
              <span className={styles.dotFailed} />
              Failed: {countBy(STATUS.FAILED)}
            </span>
            <span className={styles.liveHint}>
              Each card updates in real time as emails complete
            </span>
          </div>
        )}

        {/* Summary after completion */}
        {emailSummary && !emailLoading && (
          <div className={styles.summaryBar}>
            <span className={styles.sumSent}>✅ {emailSummary.sent} sent</span>
            {emailSummary.skipped > 0 &&
              <span className={styles.sumSkipped}>⏭ {emailSummary.skipped} skipped (no email)</span>}
            {emailSummary.failed > 0 &&
              <span className={styles.sumFailed}>❌ {emailSummary.failed} failed</span>}
          </div>
        )}

        {/* Employee cards */}
        <div className={styles.grid}>
          {employees.map((emp, i) => {
            const status = emailStatus[i] || STATUS.IDLE;
            return (
              <div key={i} className={`${styles.empCard}
                ${status === STATUS.SENT    ? styles.cardSent    : ''}
                ${status === STATUS.FAILED  ? styles.cardFailed  : ''}
                ${status === STATUS.SENDING ? styles.cardSending : ''}
                ${status === STATUS.SKIPPED ? styles.cardSkipped : ''}
              `}>
                <div className={styles.avatar}>
                  {(emp.name || 'U').charAt(0).toUpperCase()}
                </div>
                <div className={styles.info}>
                  <div className={styles.empName}>{emp.name || 'Unknown'}</div>
                  <div className={styles.empMeta}>
                    {emp.email?.trim()
                      ? <span className={styles.hasEmail}>{emp.email}</span>
                      : <span className={styles.noEmail}>{emp.designation || '—'}</span>}
                  </div>
                  {status !== STATUS.IDLE && (
                    <div className={`${styles.statusBadge} ${styles['badge_' + status]}`}>
                      {status === STATUS.SENDING && '⏳ Sending…'}
                      {status === STATUS.SENT    && '✅ Sent'}
                      {status === STATUS.FAILED  && '❌ Failed'}
                      {status === STATUS.SKIPPED && '⏭ No email'}
                    </div>
                  )}
                </div>
                <div className={styles.empActions}>
                  <button className={styles.iconBtn} title="Preview"
                    onClick={() => setPreview(emp)}>👁</button>
                  <button className={styles.iconBtn} title="Download PDF"
                    onClick={() => downloadOne(emp, i)} disabled={dlLoading[i]}>
                    {dlLoading[i] ? '⏳' : '⬇'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      {preview && (
        <PayslipModal
          employee={preview}
          company={company}
          onClose={() => setPreview(null)}
          onDownload={() => downloadOne(preview, employees.indexOf(preview))}
        />
      )}
    </>
  );
}
