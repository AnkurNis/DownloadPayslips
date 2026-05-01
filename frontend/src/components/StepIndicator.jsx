import React from 'react';
import styles from './StepIndicator.module.css';

const STEPS = ['Upload Excel', 'Company Info', 'Preview & Review', 'Download'];

export default function StepIndicator({ current }) {
  return (
    <div className={styles.steps}>
      {STEPS.map((label, i) => {
        const n = i + 1;
        const state = n < current ? 'done' : n === current ? 'active' : 'idle';
        return (
          <React.Fragment key={n}>
            <div className={`${styles.step} ${styles[state]}`}>
              <div className={styles.num}>
                {state === 'done' ? '✓' : n}
              </div>
              <span className={styles.label}>{label}</span>
            </div>
            {i < STEPS.length - 1 && <div className={styles.sep} />}
          </React.Fragment>
        );
      })}
    </div>
  );
}
