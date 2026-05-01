# Deploying to Railway — Step by Step

## 1. Push to GitHub

```bash
cd niscom-payroll          # your project folder
git init
git add .
git commit -m "Initial commit"

# Create a NEW PRIVATE repo on github.com first, then:
git remote add origin https://github.com/YOUR_USERNAME/niscom-payroll.git
git branch -M main
git push -u origin main
```

## 2. Create Railway project

1. Go to https://railway.app and sign in with GitHub
2. Click **New Project**
3. Click **Deploy from GitHub repo**
4. Select your `niscom-payroll` repo
5. Railway will detect the `railway.toml` and use the **Dockerfile** automatically
6. Click **Deploy Now**

## 3. Set environment variables

After the first deploy starts, go to your service → **Variables** tab and add:

| Variable | Value | Notes |
|----------|-------|-------|
| `APP_PIN` | `your6digitpin` | The PIN users enter to access the app |
| `PORT` | `8080` | Railway sets this automatically — no need to add manually |

After adding `APP_PIN`, Railway redeploys automatically.

## 4. Get your URL

Once deployed (takes ~3–5 minutes for the first build):
- Go to your service → **Settings** → **Networking**
- Click **Generate Domain** to get a free `.railway.app` URL
- Share this URL with your team

## 5. Verify it works

Open the URL → you should see the PIN login screen.
Enter `123456` (or whatever you set as `APP_PIN`) → the app opens.

---

## Troubleshooting

**Build fails with "run script missing"**
→ Make sure `railway.toml` is at the ROOT of the repo (same level as `Dockerfile`)
→ In Railway dashboard: Service → Settings → Builder → manually select **Dockerfile**

**App loads but API calls fail (404)**
→ Check the deploy logs for Java startup errors
→ Make sure `APP_PIN` variable is set

**Port errors in logs**
→ Railway automatically sets the `PORT` env variable — don't hardcode 8080

**Want a custom domain (e.g. payroll.niscom.in)?**
→ Upgrade to Railway Hobby plan ($5/month)
→ Service → Settings → Networking → Custom Domain
