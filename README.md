# SocietySathi: staff management for residential societies

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/Vani0723/Society-Sathi)

### 🔗 Live demo: **https://society-sathi-6xhf.onrender.com**

**Try it:** demo logins all use the password `password123`: resident `9100000001`, cook `9200000001`, guard `9000000001`, society admin `9300000001`. To see the new-resident flow (forced password change on first login), use `9100000004` with password `welcome123`.
The free hosting sleeps when unused, so the first visit can take about a minute, and demo data resets now and then.

> **Hosting:** the button above puts it on Render's free plan. To run it on your own server with Docker and HTTPS, see [DEPLOY.md](DEPLOY.md).

Residents find and hire cooks, maids and repair workers. Residents sign up with their phone number and confirm their email, or the society office adds them and they get a temporary password by email. Each society has an admin who creates guard accounts and verifies staff IDs. Staff mark their leave (for example, going home in December or June). Security guards replace the paper gate register with a tap-to-mark IN/OUT screen. Residents get an alert when their cook or maid enters or leaves the society.

## Stack

| Layer    | Tech |
|----------|------|
| Backend  | Java 21+, Spring Boot 3.5, Spring Security (JWT), Spring Data JPA, Bean Validation |
| Database | H2 (file, zero setup) by default · MySQL via the `mysql` profile |
| Frontend | React 19 + Vite, React Router, plain CSS (mobile-first), installable PWA with service worker |
| Push     | Standard Web Push (RFC 8291 / 8188 / 8292) built on JDK crypto only, no extra libraries |

## Run it

```bash
# 1. Backend  → http://localhost:8080
cd backend
mvn spring-boot:run
#   or with MySQL: mvn spring-boot:run -Dspring-boot.run.profiles=mysql  (env: DB_USER, DB_PASSWORD, DB_HOST)

# 2. Frontend → http://localhost:5173  (proxies /api to :8080)
cd frontend
npm install
npm run dev
```

### Using it on phones (QR scanning)
Browsers only allow camera access over **https** or on `localhost`. To try the guard's QR scanner on a real phone:

```bash
cd frontend
npm run dev:phone        # prints https://<your-PC-IP>:5173. Open that on a phone on the same Wi-Fi
```
The certificate is self-signed, so tap "Advanced → proceed" once on the phone. Browsers won't run a service worker on a self-signed certificate, though, so **installing the app and push alerts need a real https address**. For phone testing, use a tunnel such as `cloudflared tunnel --url http://localhost:5173` or `ngrok http 5173`. In production, put the app behind a real https domain.

Demo accounts are created on first start. The password for all of them is `password123`.

| Role      | Phone      | Notes |
|-----------|------------|-------|
| Resident  | 9100000001 | Riya, Green Park, A-101. Has Sunita as her regular cook |
| Resident  | 9100000002 | Aman, Green Park, B-204 |
| Resident  | 9100000003 | Neha, Green Park, C-302: **pending approval** (fresh database only) |
| Resident  | 9100000004 | Kabir, Green Park, D-401. Password `welcome123`: added by the office, so the app asks him to set his own password first |
| Staff     | 9200000001 | Sunita (cook). On leave 20 Dec to 15 Jan |
| Staff     | 9200000002 | Lakshmi (cook) |
| Staff     | 9200000003–5 | Maid, electrician, plumber |
| Security  | 9000000001 | Green Park gate |
| Security  | 9000000002 | Sunrise gate |
| Admin     | 9300000001 | Green Park society admin |
| Admin     | 9300000002–3 | Sunrise / Lakeview admins |

To reset the demo data, stop the backend and delete `backend/data/`.

## What each role can do

**Resident**
- **Today** screen: for each of their staff, shows *Not arrived / Inside now / Came & left / On leave*, with times. Updates on its own.
- 30-day attendance for each staff member, taken from the gate entries.
- **Find staff** by category and by "free on date". Staff who are on leave or fully booked are filtered out, and people who work in the resident's society are listed first.
- Request work as **regular**, **temporary** (while the usual cook or maid is away) or **one-time** (repairs).
- Alerts when their staff enter or leave, go on leave, or accept or decline a request.

**Staff (cook / maid / repair)**
- Accept or decline requests, see where they work, and stop working at a flat.
- **Gate pass:** a QR code plus a 6-digit code to show the guard when entering and leaving. It changes every 90 seconds and works only once, so a forwarded screenshot is useless.
- Add leave. Every family they work for is alerted at once, so they can book a replacement in time.
- Turn "I can take more work" on or off, and edit skills, rate and the societies they serve.
- See their own gate history.

**Everyone: Profile** (tap your name or initials in the top bar)
- See your account details, edit your name, alternate number and owner/tenant status, and change your password.
- **Residents:** *Staff working for me*, plus **"Add staff who already works for me"**: look them up by mobile number, and they confirm in their app. This stops people adding a stranger and tracking their gate entries. Also *My clubhouse access*.
- **Staff:** the work profile (skills, rate, availability, societies).

**Everyone: Society tab**
| Section | Residents and guards | Staff | Admin can |
|---|---|---|---|
| 📢 **Notices** | All notices, pinned ones first, and an alert for each new one | Only notices marked *everyone*; alerted only for urgent ones | Post, pin and delete. Choose the audience (*residents and security* or *everyone*) and the type (general, maintenance, urgent, event, rules) |
| 📞 **Contacts** | Office, committee, security (including guard accounts), maintenance and emergency numbers, with tap-to-call | Same | Add and remove contacts; a link to manage guard accounts |
| 🏊 **Club** | Pool, gym, courts and so on, with timings, rules, open/closed/maintenance status, and **"✔ You have access" / "🔒 Members only"** | n/a | Add and edit facilities and their status (residents are alerted), grant or remove **per-flat memberships** with an optional expiry. Guards can view member flats to check entry |
| 🎉 **Events** | Upcoming events, with an alert for each new one | n/a | Add and delete events |

**Society admin** (secretary or committee member; one or more per society)
- **Overview:** staff inside now, gate entries today, residents, guards, and how many staff are verified.
- **Add new residents** with their name, flat and phone number. They get a text with their login (their phone number) and a temporary password that works for 7 days. On first login the app makes them choose their own password before anything else. *Send new password* does the same for a resident who forgot theirs.
- **See who signs up.** Residents who confirmed their email can use the app at once, with no approval needed. The admin gets an alert for each one and can disable anyone who doesn't belong.
- **Create guard accounts** for each guard or shift, and disable them when a guard leaves. Disabling logs the guard out at once.
- **Verify staff** who work in the society after checking their ID. Residents see a ✔ Verified badge, and only the society that verified someone can remove the badge.
- View the gate register and the "inside now" list. Admins can't mark gate entries themselves; only guards can.
- Can only manage residents and guards of **their own** society, never other admins.

**Security guard**
- **Scan QR:** the camera opens, and the app marks entry if the person is outside or exit if they're inside. The guard sees the person's name, work type and **✔ ID verified / ⚠ not verified**, to match against who is standing at the gate. If the camera doesn't work, the guard types the 6-digit code.
- For staff without a smartphone: search by name or phone, then tap **IN**. The "inside now" list has an **OUT** button for each person.
- A day-wise digital register to replace the paper book.
- Guards can't self-register. The society admin creates their accounts.

## Real-time updates
Every logged-in tab keeps one **Server-Sent Events** stream open (`GET /api/events`). Events are pushed only after the database change is saved.

| Event | Sent to | Effect in the app |
|---|---|---|
| `notification` | the user it's for | Toast pop-up, unread badge, and the screen refreshes (e.g. a resident's "Today" status changes to *Inside now* the moment the guard scans). If the tab is in the background and the user allowed it, a browser notification appears too. |
| `gate` | all guards and admins of that society | "Inside now" lists and the register refresh, so several guards at one gate stay in sync. |

- In testing, an alert reached the resident about **0.4 s** after the guard's scan.
- The green dot next to your name in the top bar means the live connection is on. If it drops, the app reconnects by itself and refreshes. A 60-second poll remains as a fallback.
- When an admin disables an account, that user's live stream is closed right away.
- The stream uses `fetch` with the `Authorization` header (not `EventSource`), so the token never appears in URLs or server logs.

## Install as an app and get push alerts
SocietySathi is a **Progressive Web App**: it installs to the home screen and opens full-screen like a native app.

- **Android / desktop Chrome / Edge:** tap **📲 Install app** in the top bar (or use the browser's menu, then Install).
- **iPhone (iOS 16.4+):** Safari, then **Share → Add to Home Screen**, then open it from the home screen. The app shows this tip on iPhones. Apple only allows push for web apps added to the home screen.
- **Push alerts** work even when the app is closed: tap **🔔 Turn on alerts** once. Tapping an alert opens the right screen (the resident's *Today*, the staff's *My work*, and so on). While the app is open and in front, you get the in-app pop-up instead, not both.
- **Offline:** the app shell still opens without a network and shows an offline banner. Data screens need a connection.
- **Logging out** removes the device's push subscription, so a shared phone never gets the previous user's alerts. Disabling an account removes all its devices. Devices the push service reports as gone (404/410) are deleted automatically.

**How push works:** the browser gives the server a push address on Google's, Mozilla's, Microsoft's or Apple's push service. The server encrypts each alert for that one device (ECDH P-256 + AES-128-GCM, RFC 8291), signs a VAPID token (ES256, RFC 8292), and posts it there.
- **Allowed addresses:** only those four push services' hosts are accepted, both when a device registers and when sending, so the feature can't be abused to make the server call arbitrary URLs (SSRF).
- **Server keys:** the VAPID key pair is generated into `backend/data/vapid.properties` on first start (git-ignored). In production set `VAPID_PUBLIC_KEY` / `VAPID_PRIVATE_KEY` and `PUSH_SUBJECT` (a real `mailto:` or `https:` contact). Never change the keys afterwards, or every device must subscribe again.

**What was verified:**
- An independent implementation (Node's `http_ece`) decrypted the server's messages and validated its VAPID signature.
- Google's push service (FCM) accepted live pushes (HTTP 201).
- A headless Chrome registered the service worker, recognised the app as installable, subscribed through FCM, and unsubscribed on logout.
- The final hop to a visible notification has to be checked in a normal (non-headless) browser.

## Privacy rules built in
- Staff phone numbers are hidden in the public directory. They are shared only after a request is accepted (guards can always see them, to verify people at the gate).
- Residents can only see attendance for staff who work, or have worked, for them.
- Guards only see and act on entries for their own society.

## API overview

All endpoints are under `/api`. Send `Authorization: Bearer <token>` except for login, register and the societies list.

| Method | Path | Who |
|---|---|---|
| POST | `/auth/register`, `/auth/login` · GET `/auth/me` | all |
| POST | `/auth/verify-email`, `/auth/resend-code`, `/auth/forgot-password`, `/auth/reset-password` | public |
| POST | `/auth/set-password` (first login with a temporary password) | logged in |
| GET | `/societies` | public |
| GET | `/staff?category=&date=&onlyAvailable=` · `/staff/{id}` | logged in |
| GET/PUT | `/staff/me` · GET/POST `/staff/me/leaves` · DELETE `/staff/me/leaves/{id}` · GET `/staff/me/attendance` | staff |
| POST | `/engagements` | resident |
| GET | `/engagements/mine` · POST `/engagements/{id}/end` | resident, staff |
| POST | `/engagements/{id}/accept`, `/reject` | staff |
| GET | `/resident/my-staff` · `/resident/my-staff/{staffId}/attendance?days=30` | resident |
| GET | `/gate/staff?q=` · `/gate/inside` · `/gate/logs?date=` · POST `/gate/entry` · `/gate/scan` · `/gate/{id}/exit` | security |
| POST | `/staff/me/gate-pass` (single-use QR/6-digit pass, 90 s) | staff |
| GET | `/notifications` · POST `/notifications/read-all` | all |
| GET/PUT | `/profile` (PUT) · POST `/profile/password` · GET `/staff/lookup?phone=` (resident) | all |
| GET | `/societies/{id}/directory` · `/notices` · `/amenities` · `/amenities/{a}/members` · `/events` | members of that society (staff: directory and notices) |
| POST/PUT/DELETE | `/societies/{id}/contacts…` · `/notices…` · `/amenities…` · `/amenities/{a}/members…` · `/events…` | that society's admin |
| GET | `/admin/summary` · `/admin/residents?status=` · `/admin/guards` · `/admin/staff` | admin |
| POST | `/admin/residents` (add, emails the login) · `/admin/users/{id}/reset-password` · `/admin/residents/{id}/approve` · `/admin/guards` · `/admin/users/{id}/enable`, `/disable` · `/admin/staff/{id}/verify`, `/unverify` | admin |

## Project layout

```
backend/src/main/java/com/societystaff/
  model/        JPA entities: User (with AccountStatus), Society, SocietyContact, Amenity, AmenityMembership, SocietyEvent, Notice, StaffProfile, StaffLeave, Engagement, GateLog, Notification
  repository/   Spring Data repositories
  dto/Dtos.java request/response records
  service/      business logic (auth, profile, society info, admin, staff, engagements, gate, gate passes, resident, notifications, live events)
  push/         Web Push: encryption + VAPID (WebPushCrypto), key storage, delivery
  web/          REST controllers
  config/       security (JWT), error handling, demo data seeder
frontend/src/
  pages/resident, pages/staff, pages/security, pages/admin, pages/society, pages/Profile.jsx, components/, api.js, auth.jsx, live.jsx, pwa.js
frontend/public/
  sw.js         service worker (offline shell, push, notification taps) · manifest.webmanifest · icons/
```

## Roadmap ideas
- **Platform super-admin**: onboard new societies and appoint their admins (societies and their first admin are seeded for now).
- SMS or WhatsApp alerts for staff without smartphones.
- Live connections are kept in server memory, which is fine for one server. For several servers, fan events out through Redis pub/sub.
- **Printed QR cards** for staff without smartphones (needs a different anti-copy check, e.g. guard confirms a photo).
- Gate passes are kept in server memory, which is fine for one server. Move them to Redis or a table if you run several servers.
- Event RSVPs ("12 going"), facility slot booking (badminton court, party hall), and photos on notices.
- Ratings and reviews, monthly salary and attendance summary, and staff photos.
- Flyway migrations instead of `ddl-auto=update` before going to production. Set the `JWT_SECRET` env var.
- Deploy as a PWA so it installs on phones like an app.

## Rates, availability and layout

- **Three rates per staff member:** per month (regular work), per day (temporary cover) and per visit (one-time job). Staff set these at sign-up or under *My profile → Work profile*, together with their working days and the times of day they are free for new work.
- **Availability for a chosen day:** *Find staff* has a "Needed on" date. Each card shows the status for that day (available, weekly off day, on leave, or fully booked), a 7-day strip, and the free time slots.
- **Cost estimate:** when you send a request, the form shows the estimated cost: the monthly rate, the per-visit rate, or working days × daily rate for a short stint.
- **Layout:** on phones there is a bottom tab bar and a single column. From 900px wide (laptops) there is a left sidebar, card grids, two-column pages, centred dialogs and a split login screen.

## Club membership: automatic, with the admin only for exceptions

There are three ways a flat gets access to a members-only facility (pool, gym and so on). Only the last needs the admin.

| How | What happens | Admin needed? |
|---|---|---|
| **Join / renew in the app** | Resident picks 1 month, 3 months or 1 year and pays (UPI, card, net banking). Access is given the moment the payment is verified. Renewing adds the months on top of the current end date. The resident and the admin both get an alert. | No |
| **Office member list** | Admin opens *Members* on a facility, then *Upload office member list (CSV)*. Every flat on the list gets access at once. Waiting "I'm a member" requests from those flats are approved automatically. Uploading an updated list later refreshes the dates. | Only the one-time upload |
| **"I'm a member" request** | For a resident who isn't on the uploaded list. It waits for the admin to approve or reject it. | Yes |

**Fees:** the admin sets the membership fees when editing a facility (*Members only* → 1 month / 3 months / 1 year). If no fee is set, joining happens only through the office.

**The member list file** can come straight from Excel or Google Sheets saved as CSV:

- The columns are found by name. "Flat / Unit / Apartment" is the flat, "Card no / Membership ID / Receipt" is the card number, and "Valid till / Expiry / End date" is the end date. Other columns (name, serial number) are ignored. A file with no header row is read as flat, card number, valid until.
- Dates can be written as 31/03/2027 (day first), 31-3-27, 2027-03-31, 31 Mar 2027 or "Lifetime".
- Flat numbers match however they're typed: `a101`, `A 101` and `A-101` are the same flat.
- Rows that are expired, duplicated or unreadable are skipped and listed. A membership paid for in the app is never shortened by a list.

**Payments:** set `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET` (from the Razorpay dashboard) before starting the backend to take real payments. The server works out the amount itself and checks Razorpay's signature before giving access. Without keys the app runs in **demo mode**: the payment step is simulated, no money moves, and it's clearly marked as a demo.

## Logging in

| Who | How they get in |
|---|---|
| **Resident who signs up** | Phone number, password, flat and **email**. A 6-digit code goes to the email (valid 10 minutes, 5 tries, a new one after 60 s). Once it's entered, they're in, with no waiting for the admin. |
| **New resident added by the office** | The admin adds them with their email. They get an email: login = their phone number, plus a temporary password valid for 7 days. The first login opens a *choose your password* screen, and the server blocks every other feature until it's done. |
| **Forgot password** | *Forgot password?* on the login screen sends a code to their email. The office can also use *Send new password*, which emails a new temporary one. |

**Email:** set `BREVO_API_KEY` (free Brevo account, works on Render), or SMTP with `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` (for example Gmail with an app password). Set `MAIL_FROM` to the sender address.
The same email settings send new residents their login details. `PUBLIC_URL` is put in that email as the app link (Render fills it in by itself). For local runs, these settings can go in the project's `.env` file (see `.env.example`).
**Without keys** the app runs in **demo mode**: the email code is shown on screen and the admin sees the temporary password with a *copy message* button. Set `SHOW_DEMO_CODES=false` to stop showing codes on a real site.

## Working hours and how much staff take on

- **Cooks and maids** can be booked from **7 AM to 9 PM**; **repair workers** (electrician, plumber and so on) from **9 AM to 9 PM**. Every request asks for the time they should come (and an optional second visit, such as evening cooking), and times outside these hours are refused.
- Nobody knows how long a job at a flat will take, so **staff decide their own limits** in their profile:
  - **Flats at a time**: regular and few-day work (defaults: cook 5, maid 6, repair 2).
  - **One-time jobs a day** (defaults: cook and maid 2, repair 4).
- When a limit is reached, the staff member shows as **Fully booked** for those dates, new requests are refused, and they can't accept more by mistake. Search cards show hours and how full they are, for example *Flats 3/5 · Jobs on 18 Dec 1/4*.
- Guards see a warning if a staff member is scanned in outside their working hours.
