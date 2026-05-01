# Niscom Payroll

Payslip generation application for Niscom Tele Infra Pvt. Ltd.
Upload an Excel file → generate branded PDF payslips → download individually or as ZIP.

---

## Local Development

**Prerequisites:** Java 17+, Maven 3.9+, Node.js 20+

```bash
# Terminal 1 — Backend (http://localhost:8080)
cd backend && mvn spring-boot:run

# Terminal 2 — Frontend (http://localhost:5173)
cd frontend && npm install && npm run dev
```

---

## Free Deployment — Single URL (Railway)

1. Push this folder to a **GitHub repository**
2. Go to [railway.app](https://railway.app) → Sign up free (GitHub login)
3. **New Project → Deploy from GitHub repo** → select your repo
4. Railway detects the `Dockerfile` automatically
5. Click **Deploy** — in ~3 minutes you get a URL like:
   `https://niscom-payroll-production.up.railway.app`
6. Share that one URL — it serves the full app (UI + API)

**Railway free tier:** 500 hours/month, 512 MB RAM — sufficient for internal use.

### Alternative: Render.com

1. Push to GitHub
2. [render.com](https://render.com) → New → Web Service → connect repo
3. Environment: Docker, Plan: Free → Deploy
4. Get a `*.onrender.com` URL (spins down after 15 min inactivity on free tier)

---

## Excel Template Columns

Download the template from the app header. Column names are matched flexibly.

| Column | Example |
|---|---|
| Emp ID | EMP001 |
| Name | Paramasivam Deiveegan |
| Designation | AM Engineer |
| Department | Engineering |
| Project Name | Spark Project |
| Location | Delhi |
| UAN Number | 101881365505 |
| Account Number | 50100691466138 |
| IFSC Code | HDFC0001075 |
| PAN | ABCDE1234F |
| Basic Salary | 9000 |
| HRA | 3600 |
| LTA | 2700 |
| Personal Allowance | 5134 |
| City Allowance | 2000 |
| Performance Pay | 1462 |
| Miscellaneous | 0 |
| Provident Fund | 1696 |
| ESIC | 0 |
| TDS | 0 |
| Professional Tax | 200 |
| Salary Advance | 0 |
| Working Days | 28 |
| Leave Taken | 0 |

---

## Data Privacy

**Nothing is stored.** No database, no file writes, no browser storage (no
localStorage / sessionStorage / cookies). All employee data is processed
in-memory per HTTP request and garbage-collected after the response is sent.
This disclaimer is printed on every generated payslip.

---

## API Endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/api/payslip/parse` | Excel → JSON employee list (preview) |
| POST | `/api/payslip/generate` | Single employee JSON → PDF |
| POST | `/api/payslip/generate-bulk` | All employees JSON → ZIP |
| POST | `/api/payslip/upload-and-zip` | Excel + company params → ZIP |
