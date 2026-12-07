# Deal Heaven Sales Management — Mobile App (Android) · Project brief

Read this whole file before writing any code. It is the single source of truth for the mobile app.

## The business and the system
Roman runs **Deal Heaven** (Chromebook refurbishing and resale, Sheikhupura, Pakistan; money in **PKR**, shown as `Rs 12,500`).
A **desktop app** already exists and is in daily use: `C:\Users\l\Documents\dh-electron\dealheaven-v2` (Electron + React + SQLite).
It syncs everything to a **Supabase** project. This mobile app is its **companion**: same Supabase project, same data, same team logins.
The mobile app must **never change the database schema or the sync rules** — the desktop app depends on them.

## Folder layout (this folder)
| Path | What |
|---|---|
| `CLAUDE.md` | this brief |
| `PROMPTS.md` | the phase-by-phase build prompts |
| `design/` | **locked** screen designs, one file per screen (390×844). Match them exactly. |
| `supabase/` | `supabase-setup.sql` (all tables, source of truth) and `payments-table.sql` |
| `app/` | the Expo app (created in phase 1) |

## Tech stack (decided)
- **Expo (managed workflow) + TypeScript + Expo Router**, Android first. Use **Node 22 LTS**.
- Local DB: **expo-sqlite** (offline first — the app works with no internet and syncs later).
- Cloud: Supabase **REST (PostgREST) + Auth over `fetch`** — the same calls the desktop makes. Never ship a service-role key.
- Secrets: **expo-secure-store** (refresh token only — never the shop password).
- PIN hashing: `@noble/hashes` scrypt (pure JS, works in React Native).
- UI: `expo-blur` (glass bar), `react-native-reanimated` (bubble animation), `expo-local-authentication` (fingerprint),
  `expo-camera` (barcode scan for tracking IDs), `expo-print` + `expo-sharing` (invoice PDF), `expo-font` with
  **Bricolage Grotesque** (headings, big numbers), **Hanken Grotesk** (UI text), **JetBrains Mono** (invoice no., amounts, tracking IDs).
- Build: **EAS** (`eas build -p android --profile preview` → installable APK).
- Roman uses **Windows + PowerShell**. Give complete PowerShell command sequences.

## Data model (local SQLite mirrors the Supabase tables exactly — see `supabase/supabase-setup.sql`)
Every synced table has `id` (text), `created_at`, `updated_at` (ISO-8601 strings), `deleted` (0/1 soft delete).
Locally each table also has `synced` (0/1) — **never sent to the cloud**. New ids: `'x' + Date.now().toString(36) + random(6)`.

- **sales** — one sale line: `invoice_no, model_name, storage, charger, condition, display, category ('chromebook'|'part'|'accessory'), qty,
  buy_price, sale_price, profit` (profit is stored; may differ from sale−buy), `reseller, reseller_price, reseller_profit,
  customer_name, phone, city, address, order_type, platform, hunter, payment_method, payment_status ('received'|'cod_pending'),
  courier, tracking_id, status, confirmation, notes, src, date (YYYY-MM-DD)`.
- **status**: `delivered | pending | returned | replacement | dead | gift | personal`.
  Profit totals count sales with status `delivered` or `gift`; wholesale orders count unless `returned|dead|replacement|personal`.
- **wholesale_orders** (bulk orders) — `order_no, customer_name` (= reseller name), `phone, city, status, payment_status, payment_method, hunter, notes, date, src`.
- **wholesale_items** — `order_id, model_name, qty, buy_price, sale_price` (per unit), `storage, profit` (line total; when NULL use (sale−buy)×qty), `updated_at, deleted`.
- **resellers** — `name, type, city, phone, payout_due, old_name`. A reseller's workbook = sales where `lower(reseller)=lower(name)` + bulk orders where `lower(customer_name)=lower(name)`.
- **payments** (cash book) — `kind ('in'|'out'), amount (≥0), date, party, category, method, reference, notes, sale_id, order_id, created_by`.
- **models** — `name, board, vendor, cpu, ram, screen, touch, buy_price, stock`. **vendors** — `name, city, phone, notes`.
- **users** — team logins `name, role ('owner'|'partner'|'staff'), pin_hash`.
- **audit_log** — append-only, primary key `gid` (not `id`): `user_id, user_name, action, entity, entity_id, snapshot, at`.
- **app_settings** — shared settings (`receipt_style, receipt_size, auto_lock_minutes`), key/value/updated_at.

## Sync protocol (copy it exactly — this is how the desktop does it)
- Every cloud table has `srv_at timestamptz`, set by a trigger to the server clock on every insert/update.
- **Sign-in**: `POST {url}/auth/v1/token?grant_type=password` (apikey = anon key) with shop email + password → keep only `refresh_token`
  (SecureStore). Later: `grant_type=refresh_token`. If refresh fails, ask to sign in again. Headers for REST: `apikey: <anon>`, `Authorization: Bearer <access_token>`.
- **Push** (per table): rows with `synced=0`, chunks of 1000 → `POST {url}/rest/v1/<table>` with
  `Prefer: resolution=merge-duplicates,return=minimal`, body = rows without `synced` (and without local-only columns).
  Then set `synced=1` **only where `updated_at` is still the value you sent** (an edit made during upload must upload again).
- **Pull** (per table): cursor `sync_cursor_<table>` = biggest `srv_at` seen. Request
  `?select=*&order=srv_at.asc&limit=1000&offset=N&srv_at=gt.<cursor minus 2 minutes>` and page until a page has < 1000 rows.
- **Apply**: last-write-wins by `updated_at` (ISO string compare): replace local only if the remote `updated_at` is newer.
  `audit_log`: insert only if `gid` is missing. Drop `srv_at` before saving. Saved rows get `synced=1`.
- One sync at a time. Auto-sync: 3 s after any change, every 60 s while open, and when the app returns to foreground.
- Deletes are soft (`deleted=1`, `updated_at=now`, `synced=0`).
- **Invoice numbers on the phone use the prefix `DHM-`** (next = highest DHM- number + 1) so they never clash with the desktop's `DH-`.

## Team login, roles and security
- First run = **Join from cloud**: Project URL, anon key, shop email, shop password → sign in → full pull (including `users`) → PIN screen.
- **PIN check** (same hash the desktop writes): `pin_hash = "scrypt$<salt>$<hash>"`. Compute
  `scrypt(pin, salt, { N: 16384, r: 8, p: 1, dkLen: 32 })` where **pin and salt are UTF-8 strings** (salt is the 32-char hex text itself),
  compare hex to `<hash>` in constant time. PIN = 4–8 digits. 5 wrong tries → locked 60 s.
- Roles: **owner** (everything), **partner** (everything except team & cloud settings), **staff** (add sales, view sales/invoices; **never sees
  buy_price, profit, reseller_profit or wholesale item cost/profit** — hide them in UI and never compute them on staff screens).
- Auto-lock after `auto_lock_minutes` (default 10) in background/idle. Fingerprint unlock is optional per phone (expo-local-authentication), and
  falls back to PIN. Write `audit_log` rows for login, create/update/delete sale, mark paid, payments entries.

## Design (locked — match `design/` exactly)
Each file in `design/` is one screen. Inline styles are the exact look; `{{c.x}}` values come from the `tok(mode, theme)` function at the
bottom of each file (copied below). Ignore the template syntax (`<sc-for>`, `<sc-if>`, `{{…}}`) — it only drives the mockup.
- Screens: **Main** (Home), **Lock**, **Settings**, **NewSale**, **Search** (Sales), **Invoice**, **Payments** (money *due*, opened from the Home card),
  **Cashbook** (= the **Payments** tab: money in/out), **Workbook** (one reseller), **TabBar**, **Themes** (all 8 theme combos).
- Bottom bar: floating round frosted-glass pill (Home · Sales · Payments · Resellers) + round accent **New sale** button beside it.
  Active tab = glass bubble (accent tint + accent outline) that slides with a spring and squashes to scale(1.14, 0.84) while moving.
- Themes: mode **Light / Dark / System** × accent **Gold / Emerald / Sapphire / Rose**; backgrounds tinted by the accent.
  Profit is always green, money due always red. No glows; 1 px hairline borders; radius 20 cards / 16 rows / 14 inputs; touch targets ≥ 44 px.

### Theme tokens (exact values)
```js
// accent per theme (dark, light) and neutrals tinted by the accent
const PAL = {
  gold:     { d: ['#E8B454', '232,180,84'], l: ['#9A6A12', '154,106,18'], deep: '#7A520C', nd: ['#100E0A', '#1A1712', '#231F17'], nl: ['#FAF7F1', '#F2ECE1'] },
  emerald:  { d: ['#2DD4BF', '45,212,191'], l: ['#0F7C6E', '15,124,110'], deep: '#0A5E54', nd: ['#0A100F', '#121A18', '#18231F'], nl: ['#F3F7F5', '#E7F0EC'] },
  sapphire: { d: ['#60A5FA', '96,165,250'], l: ['#1D5FD1', '29,95,209'], deep: '#16479E', nd: ['#0A0D14', '#121722', '#19202D'], nl: ['#F3F5FA', '#E6ECF6'] },
  rose:     { d: ['#FB7185', '251,113,133'], l: ['#C8174A', '200,23,74'], deep: '#951038', nd: ['#120A0D', '#1C1216', '#26181E'], nl: ['#FAF4F6', '#F4E6EB'] }
};
function tok(mode, theme) {
  const L = mode === 'light';
  const P = PAL[theme] || PAL.gold, p = P[L ? 'l' : 'd'];
  const b = L
    ? { bg: P.nl[0], surface: '#FFFFFF', surface2: P.nl[1], line: 'rgba(' + p[1] + ',0.16)', field: '#FFFFFF', text: '#17191C', muted: '#5B6168', soft: '#2E3236', profit: '#0B7D56', pr: '11,125,86', due: '#B8392A', dr: '184,57,42', warn: '#8F5A00', wr: '143,90,0', glass: 'rgba(255,255,255,0.62)', glassHi: 'rgba(255,255,255,0.95)', glassEdge: 'rgba(20,30,25,0.10)', shadow: '0 10px 28px -14px rgba(' + p[1] + ',0.45)', paper: '#FFFFFF', paperText: '#17191C', paperMuted: '#5B6168', paperLine: 'rgba(20,30,25,0.12)' }
    : { bg: P.nd[0], surface: P.nd[1], surface2: P.nd[2], line: 'rgba(255,255,255,0.08)', field: P.nd[0], text: '#ECEEF0', muted: '#9CA3A8', soft: '#CDD2D6', profit: '#34D399', pr: '52,211,153', due: '#F0857A', dr: '240,133,122', warn: '#F2B84B', wr: '242,184,75', glass: 'rgba(40,44,48,0.50)', glassHi: 'rgba(255,255,255,0.16)', glassEdge: 'rgba(0,0,0,0.45)', shadow: '0 14px 34px -14px rgba(0,0,0,0.75)', paper: '#F7F4EC', paperText: '#1B2420', paperMuted: '#5C6B63', paperLine: 'rgba(27,36,32,0.14)' };
  return Object.assign(b, {
    accent: p[0], accentSoft: 'rgba(' + p[1] + ',' + (L ? 0.12 : 0.15) + ')', accentLine: 'rgba(' + p[1] + ',0.55)', onAccent: L ? '#FFFFFF' : '#0C0E10',
    profitSoft: 'rgba(' + b.pr + ',' + (L ? 0.12 : 0.12) + ')', profitLine: 'rgba(' + b.pr + ',0.35)', dueSoft: 'rgba(' + b.dr + ',0.10)', dueLine: 'rgba(' + b.dr + ',0.40)', warnSoft: 'rgba(' + b.wr + ',0.14)',
    // filled hero card: solid accent in light, accent-tinted in dark (like the Dev Hub app)
    heroBg: L ? 'linear-gradient(135deg, ' + p[0] + ', ' + P.deep + ')' : 'linear-gradient(135deg, rgba(' + p[1] + ',0.30), rgba(' + p[1] + ',0.10)) ' + P.nd[1],
    heroText: L ? '#FFFFFF' : '#ECEEF0', heroMuted: L ? 'rgba(255,255,255,0.82)' : '#B9C0C5', heroPill: L ? 'rgba(255,255,255,0.20)' : 'rgba(255,255,255,0.10)',
    bar: 'rgba(' + p[1] + ',' + (L ? 0.18 : 0.22) + ')'
  });
}
```

## Rules for whoever builds this
1. Never change the Supabase schema, column names, or the sync rules above. If something seems to need it, stop and ask Roman.
2. Test against a **copy** of the Supabase data (a second Supabase project) until sync is proven; then switch to the real one.
3. Keep `design/`, `supabase/`, `CLAUDE.md`, `PROMPTS.md` untouched. App code lives in `app/`.
4. After each phase: run the app, tell Roman exactly how to test it on his phone (Expo Go), and list what is done / not done.
