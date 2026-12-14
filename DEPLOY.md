# Deploying SocietySathi

## Easiest: Railway (no server to manage)

`railway.json` in the repository tells Railway to build the `Dockerfile`, check `/api/societies` for health, and restart
on failure. Railway redeploys on every push to `main`.

1. Go to https://railway.com, click **Login → GitHub**, and allow access to the **Society-Sathi** repository.
2. Click **New Project → Deploy from GitHub repo → Society-Sathi**.
3. In the service's **Variables** tab, add `JWT_SECRET` set to a random string of at least 32 characters
   (`openssl rand -base64 48`). Optionally add `SEED_DEMO_DATA` = `false` for an empty start.
4. In **Settings → Networking**, click **Generate Domain** and set the port to **8080** if asked. That gives a public
   `https://...up.railway.app` link.
5. Optional, to keep data across redeploys: right-click the service, choose **Attach volume**, and mount it at `/app/data`.

Railway has no free plan: a one-time trial credit, then Hobby at $5/month including $5 of usage. The app uses
about 300 MB of memory.

# On your own server

The app runs as two Docker containers:

- **app** holds the website and the server together, with the database stored in a Docker volume.
- **Caddy** sits in front and gets a free HTTPS certificate automatically.

HTTPS is required: the installable app, push alerts and the guard's camera QR scanner only work over HTTPS.

## What you need

- A Linux server (VPS) with Ubuntu 22.04 or 24.04. 1 GB of RAM is enough for a demo; 2 GB is more comfortable.
- Its public IP address, and SSH access to it.
- Optionally, a domain name. If you don't have one, `sslip.io` gives you a free name for your IP (see step 3).
- Ports **80** and **443** open in the server's firewall. On AWS, Google Cloud, Azure, Oracle and similar clouds, also open them in the cloud's security group.

## 1. Install Docker on the server

```bash
ssh your-user@YOUR_SERVER_IP
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER   # then log out and back in
docker compose version          # should print a version
```

## 2. Get the code

```bash
git clone https://github.com/Vani0723/Society-Sathi.git
cd Society-Sathi
```

If the repository is private, GitHub asks for a username and a personal access token instead of a password. Create the token under GitHub → Settings → Developer settings → Personal access tokens, with read access to the repository.

## 3. Settings

```bash
cp .env.example .env
nano .env
```

- **DOMAIN:** choose one of these.
  - Your own domain, for example `sathi.yourname.in`. At your domain provider, add an **A record** pointing it at the server's IP, and wait a few minutes.
  - No domain: use the IP with dashes plus `.sslip.io`. For IP `203.0.113.7` that's `DOMAIN=203-0-113-7.sslip.io`. It works straight away.
- **JWT_SECRET:** paste the output of `openssl rand -base64 48`. Keep it secret; changing it logs everyone out.
- **SEED_DEMO_DATA:** leave it as `true` for the demo societies and logins (password `password123`).
- **PUSH_SUBJECT:** your email as `mailto:you@example.com`.
- **RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET:** leave them empty for demo payments.
- **Email codes (sign-up and forgot password):** `BREVO_API_KEY` and `MAIL_FROM`, or SMTP with `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`. Empty = demo mode, where the code is shown on screen.
- **SMS for new residents:** `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM`. Empty = the admin sees the temporary password and passes it on.
- **SHOW_DEMO_CODES:** set to `false` once real email works, so codes are never shown on screen.

## 4. Start it

```bash
docker compose pull      # download the ready-made image GitHub built (fast)
docker compose up -d
```

GitHub builds a fresh image on every push to `main` (see the repository's **Actions** tab and **Packages**). If the
download fails, for example because the package is private (see *Private repository* below), build on the server
instead with `docker compose up -d --build`, which takes 5–10 minutes. Then open `https://YOUR_DOMAIN`. Caddy gets the certificate on the first visit, which takes a few seconds.

Check the status:

```bash
docker compose ps                 # app should be "healthy" after about a minute
docker compose logs -f app        # server log (Ctrl+C to stop watching)
docker compose logs caddy         # HTTPS / certificate problems show here
```

## Updating after changes

Push your changes to GitHub, then on the server run:

```bash
cd Society-Sathi
git pull
docker compose pull && docker compose up -d     # or: docker compose up -d --build
```

Wait until the push's build shows a green tick under **Actions** on GitHub before pulling; that takes about 5 minutes.

Data stays: it lives in the `sathi-data` volume, not in the container.

## Private repository

If the repository or its package is private, the server must log in once before `docker compose pull`. Create a
token at GitHub → Settings → Developer settings → Personal access tokens (classic), with the **read:packages** scope,
then run:

```bash
echo YOUR_TOKEN | docker login ghcr.io -u Vani0723 --password-stdin
```

Or make the image public on GitHub: open the package, then Package settings → Change visibility → Public.

## Backups and reset

```bash
# Back up the database and push keys to a file
docker run --rm -v society-sathi_sathi-data:/data -v "$PWD":/backup alpine tar czf /backup/sathi-backup.tgz -C /data .

# Start over with fresh demo data (deletes all data!)
docker compose down -v && docker compose up -d
```

Docker names the volume after the folder. `docker volume ls` shows its exact name, for example `society-sathi_sathi-data`.

## Troubleshooting

| Problem | Fix |
|---|---|
| Browser can't reach the site | Ports 80 and 443 aren't open (server firewall `sudo ufw allow 80,443/tcp`, and the cloud security group), or DNS isn't pointing at the server yet. |
| "Your connection is not private" or Caddy logs show certificate errors | DOMAIN must point at this server **before** starting. Fix DNS, then run `docker compose restart caddy`. |
| `JWT_SECRET is missing` when starting | Fill in `JWT_SECRET` in `.env`. |
| App keeps restarting or the server freezes | Too little memory. Add swap: `sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile`. |
| 502 Bad Gateway for the first minute | Normal: the app is still starting. |

## Before real use (not just a demo)

- Don't use the demo logins for a real society: anyone who knows `password123` can log in as the demo admin. Starting empty (`SEED_DEMO_DATA=false`) needs a first-time setup screen to create the society and its admin, which isn't built yet.
- Back up the `sathi-data` volume regularly. The built-in database is a single file; for many societies, move to MySQL using the `mysql` profile in `backend/src/main/resources/application.yml`.
- Add Razorpay keys if residents should pay for club memberships with real money.
