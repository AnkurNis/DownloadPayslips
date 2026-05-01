import React, { useState, useRef, useEffect } from 'react';
import companyLogo from '../assets/company-logo.jpeg';
import styles from './LoginScreen.module.css';

/**
 * Simple PIN gate. The entered PIN is validated against the backend
 * (/api/auth/verify) — the actual PIN never ships in the JS bundle.
 */
export default function LoginScreen({ onAuthenticated }) {
  const [pin,     setPin]     = useState(['', '', '', '', '', '']);
  const [error,   setError]   = useState('');
  const [loading, setLoading] = useState(false);
  const [shake,   setShake]   = useState(false);
  const inputs = useRef([]);

  // Auto-focus first box on mount
  useEffect(() => { inputs.current[0]?.focus(); }, []);

  const handleChange = (value, idx) => {
    if (!/^\d?$/.test(value)) return;          // digits only
    const next = [...pin];
    next[idx] = value;
    setPin(next);
    setError('');

    // Move focus forward
    if (value && idx < 5) inputs.current[idx + 1]?.focus();

    // Auto-submit when all 6 digits filled
    if (value && idx === 5) {
      const fullPin = [...next].join('');
      if (fullPin.length === 6) submitPin(fullPin);
    }
  };

  const handleKeyDown = (e, idx) => {
    if (e.key === 'Backspace' && !pin[idx] && idx > 0) {
      inputs.current[idx - 1]?.focus();
    }
    if (e.key === 'Enter') {
      const fullPin = pin.join('');
      if (fullPin.length === 6) submitPin(fullPin);
    }
  };

  const handlePaste = (e) => {
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6);
    if (pasted.length !== 6) return;
    e.preventDefault();
    const next = pasted.split('');
    setPin(next);
    inputs.current[5]?.focus();
    submitPin(pasted);
  };

  const submitPin = async (pinValue) => {
    setLoading(true);
    setError('');
    try {
      const apiBase = (import.meta.env.VITE_API_URL || '');
      const res = await fetch(`${apiBase}/api/auth/verify`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ pin: pinValue }),
      });
      if (res.ok) {
        onAuthenticated();
      } else {
        triggerError('Incorrect PIN. Please try again.');
      }
    } catch {
      triggerError('Could not reach server. Check your connection.');
    } finally {
      setLoading(false);
    }
  };

  const triggerError = (msg) => {
    setError(msg);
    setPin(['', '', '', '', '', '']);
    setShake(true);
    setTimeout(() => setShake(false), 600);
    setTimeout(() => inputs.current[0]?.focus(), 50);
  };

  const handleSubmit = () => {
    const fullPin = pin.join('');
    if (fullPin.length < 6) { setError('Please enter all 6 digits.'); return; }
    submitPin(fullPin);
  };

  return (
    <div className={styles.page}>
      <div className={`${styles.card} ${shake ? styles.shake : ''}`}>

        {/* Logo + branding */}
        <div className={styles.logoWrap}>
          <img src={companyLogo} alt="Niscom Logo" className={styles.logo} />
        </div>
        <h1 className={styles.appName}>Niscom Payroll</h1>
        <p className={styles.subtitle}>Enter your 6-digit access PIN to continue</p>

        {/* PIN boxes */}
        <div className={styles.pinRow} onPaste={handlePaste}>
          {pin.map((digit, i) => (
            <input
              key={i}
              ref={(el) => (inputs.current[i] = el)}
              type="password"
              inputMode="numeric"
              maxLength={1}
              value={digit}
              className={`${styles.pinBox} ${error ? styles.pinBoxError : ''} ${digit ? styles.pinBoxFilled : ''}`}
              onChange={(e) => handleChange(e.target.value, i)}
              onKeyDown={(e) => handleKeyDown(e, i)}
              autoComplete="off"
            />
          ))}
        </div>

        {/* Error message */}
        {error && <p className={styles.error}>{error}</p>}

        {/* Submit button */}
        <button
          className={styles.btn}
          onClick={handleSubmit}
          disabled={loading || pin.join('').length < 6}
        >
          {loading ? (
            <span className={styles.spinner} />
          ) : (
            'Unlock'
          )}
        </button>

        <p className={styles.hint}>
          Contact your HR administrator if you don't have a PIN.
        </p>
      </div>

      {/* Copyright */}
      <footer className={styles.footer}>
        © {new Date().getFullYear()} Niscom Tele Infra Private Limited. All rights reserved.
      </footer>
    </div>
  );
}
