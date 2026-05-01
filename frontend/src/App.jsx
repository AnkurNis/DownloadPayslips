import React, { useState } from 'react';
import { MONTHS, COMPANY_DEFAULTS } from './utils/helpers';
import Header        from './components/Header';
import StepIndicator from './components/StepIndicator';
import UploadStep    from './components/UploadStep';
import CompanyStep   from './components/CompanyStep';
import PreviewStep   from './components/PreviewStep';
import DownloadStep  from './components/DownloadStep';
import LoginScreen   from './components/LoginScreen';
import toast         from 'react-hot-toast';
import styles        from './App.module.css';

const now = new Date();

const defaultCompany = {
  ...COMPANY_DEFAULTS,
  payMonth: MONTHS[now.getMonth() > 0 ? now.getMonth() - 1 : 11],
  payYear:  String(now.getFullYear()),
};

export default function App() {
  const [authenticated, setAuthenticated] = useState(false);
  const [step,          setStep]          = useState(1);
  const [employees,     setEmployees]     = useState([]);
  const [excelFile,     setExcelFile]     = useState(null); // keep file for bulk ZIP
  const [company,       setCompany]       = useState(defaultCompany);
  const [generating,    setGenerating]    = useState(false);

  // Show login gate until PIN is verified
  if (!authenticated) {
    return <LoginScreen onAuthenticated={() => setAuthenticated(true)} />;
  }

  const handleParsed = (parsed, file) => {
    setEmployees(parsed);
    setExcelFile(file);
    setStep(2);
  };

  const handleGenerate = () => {
    setGenerating(true);
    setStep(4);
    toast.success('Payslips ready to download!');
    setGenerating(false);
  };

  return (
    <div className={styles.app}>
      <Header />
      <main className={styles.main}>
        <StepIndicator current={step} />

        {step === 1 && <UploadStep onParsed={handleParsed} />}

        {step === 2 && (
          <CompanyStep
            company={company}
            onChange={setCompany}
            onBack={() => setStep(1)}
            onNext={() => setStep(3)}
          />
        )}

        {step === 3 && (
          <PreviewStep
            employees={employees}
            onBack={() => setStep(2)}
            onGenerate={handleGenerate}
            generating={generating}
          />
        )}

        {step === 4 && (
          <DownloadStep
            employees={employees}
            company={company}
            excelFile={excelFile}
            onBack={() => setStep(3)}
          />
        )}
      </main>

      <footer className={styles.footer}>
        © {new Date().getFullYear()} Niscom Tele Infra Private Limited. All rights reserved.
      </footer>
    </div>
  );
}
