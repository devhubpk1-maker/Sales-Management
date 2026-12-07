# Deal Heaven Mobile — build prompts, phase by phase

Paste **one phase at a time**. Test it on your phone before pasting the next.
Every prompt assumes the builder can read `CLAUDE.md`, `design/` and `supabase/` in this folder.

---

## How to start

### With Claude Code (recommended — builds the real Android app)
```powershell
cd "C:\Users\l\Documents\DealHeaven Sales Management Mobile App"
claude
```
Claude Code reads `CLAUDE.md` automatically. Then paste Phase 1.

### With Google AI Studio (Build mode)
AI Studio makes a **web app** (React in the browser), not a real Android app. Use it to try the screens and flows.
1. Upload `CLAUDE.md` and all the files in `design/`.
2. Paste the **AI Studio prompt** at the end of this file (not the phases).
3. Connect it only to a **test** Supabase project, never your real shop data.

---

## Phase 1 — Project, themes, navigation, glass tab bar
```
Read CLAUDE.md fully, then every file in design/.
Phase 1: create the Expo app (TypeScript, Expo Router) inside app/. Use Node 22 LTS.
Build:
- Theme system: port tok(mode, theme) from CLAUDE.md exactly. Modes light/dark/system (system follows the phone), accents gold/emerald/sapphire/rose. Save the choice on the phone. One ThemeProvider + useTheme() hook.
- Fonts: Bricolage Grotesque, Hanken Grotesk, JetBrains Mono (expo-font / @expo-google-fonts).
- Navigation: tabs Home, Sales, Payments, Resellers + a round New-sale button, exactly like design/TabBar: floating round frosted-glass pill (expo-blur), active tab bubble with accent tint + outline that slides with a spring and squashes to scale(1.14, 0.84) while moving (react-native-reanimated).
- Placeholder screens for: Home, Sales, Payments (cash book), Resellers, New sale, Settings, Lock, Invoice, Payments due.
- Settings screen fully working for Appearance (Light/Dark/System) and Colour accent, matching design/Settings.
Done when: I can open it in Expo Go on my Android phone, switch all 8 themes in Settings, and the tab bubble animates.
Give me the exact PowerShell commands to run it and how to open it on my phone.
```

## Phase 2 — Local database (offline first)
```
Phase 2: local database with expo-sqlite in app/.
- Create local tables that mirror supabase/supabase-setup.sql exactly (same table and column names) plus a local-only synced column (0/1) on every table, and a local settings table for sync cursors and app settings.
- A small data layer (TypeScript) with typed functions: list/get/add/update/soft-delete for sales, wholesale_orders (+ items), resellers, models, vendors, payments; every write sets updated_at = now and synced = 0.
- Money helper: formats PKR as "Rs 12,500". Date helper: YYYY-MM-DD.
- Profit rules from CLAUDE.md (sales count delivered + gift; bulk orders count unless returned/dead/replacement/personal; wholesale line profit = stored profit or (sale − buy) × qty).
- Write unit tests for the data layer and the profit rules, and run them.
Do not build cloud sync yet. Done when the tests pass and I can see a test row on a debug screen.
```

## Phase 3 — Join from cloud + two-way sync
```
Phase 3: cloud sign-in and sync, following the "Sync protocol" section of CLAUDE.md exactly (it is how the desktop app syncs — do not invent a different one).
- First-run screen "Join your shop": Project URL (clean it: remove /rest/v1, trailing slashes, add https://), anon key, shop email, shop password. Sign in with Supabase Auth over fetch, keep only the refresh token in expo-secure-store, never store the password.
- Full pull of every table (paging 1000, srv_at cursor with 2-minute overlap, last-write-wins by updated_at, audit_log by gid).
- Push of synced=0 rows in chunks of 1000 with Prefer: resolution=merge-duplicates,return=minimal; mark synced only if updated_at is unchanged.
- One sync at a time. Auto-sync 3 s after any change, every 60 s, and when the app comes back to the foreground. Show sync status (dot + "Synced just now" / error message) on Home and in Settings, plus a Sync now button.
- Clear error messages: wrong URL, table missing (run supabase-setup.sql), not signed in / sign-in expired, no internet.
- Write tests with a fake Supabase (mocked fetch) for: first pull, push, edit during upload, conflict (newer wins), paging over 1000 rows, two phones.
Done when: I join with a TEST Supabase project, my desktop data appears on the phone, a sale added on the phone appears on the desktop after sync, and the reverse.
```

## Phase 4 — PIN lock, roles, fingerprint, auto-lock
```
Phase 4: security, matching design/Lock and design/Settings.
- Lock screen with the team users pulled from the cloud (user tiles + PIN keypad). Verify the PIN exactly as CLAUDE.md says (scrypt N=16384 r=8 p=1 dkLen=32, pin and salt as UTF-8 strings, constant-time compare) using @noble/hashes. 5 wrong PINs → locked 60 s.
- Roles: owner / partner / staff. Staff never see buy price, profit, reseller profit or bulk-order cost/profit anywhere (hide and don't compute). Staff cannot open Settings → cloud, team, or delete anything.
- Auto-lock after auto_lock_minutes (default 10) idle or when the app goes to background for that long. "Lock app now" button.
- Fingerprint unlock toggle (expo-local-authentication), per phone, falls back to PIN.
- Change my PIN (writes the same scrypt format, syncs to the desktop).
- Write audit_log rows for login, failed login, lock.
Done when: I log in with my desktop PIN, a staff login hides all profit, fingerprint works, and the app locks itself.
```

## Phase 5 — Home, Sales search, Invoice
```
Phase 5: build Home (design/Main), Sales (design/Search) and Invoice (design/Invoice) with real data.
- Home: header with sync dot and gear → Settings; filled hero card "Profit this month" + orders count; cards Payment due (→ Payments due screen) and Cash in hand (money in − out this month from payments); "Profit · last 7 days" bar chart with today in the accent colour; recent sales with icon tiles. Staff see sales count instead of profit.
- Sales: search by customer, model, invoice number, reseller, tracking ID; filter chips All / Paid / COD due / Pending / Returned; barcode scan button (expo-camera) that fills the search with a tracking number; fast list (FlashList) for 2,000+ sales.
- Invoice: Customer copy / Business copy toggle (business copy only for owner/partner, shows cost, their price, profit), Mark payment received, Edit, Share PDF (expo-print + expo-sharing to WhatsApp), Print.
Done when: all three screens match the designs in light and dark, numbers match the desktop app for the same data.
```

## Phase 6 — New sale + Payments due
```
Phase 6: New sale (design/NewSale) and Payments due (design/Payments).
- New sale: model field with suggestions from the models catalog (fills purchase price), storage chips 16/32/64/128GB, purchase and sale price with live profit (hidden for staff — staff sales take the catalog price as cost), customer, city, phone, reseller picker (from resellers), tracking ID with barcode scan, courier, Received / COD-due toggle, notes. Invoice number DHM-0001, DHM-0002 … (highest DHM- + 1). Save → audit_log → sync → open the invoice.
- Payments due: every delivered sale and bulk order with payment_status cod_pending, total at the top, one-tap "Received" per row (sets received, syncs), and select-several + "Mark as paid".
Done when: a sale made on the phone shows on the desktop with the right invoice, and marking received on the phone clears it on the desktop.
```

## Phase 7 — Payments cash book + Reseller workbooks
```
Phase 7: Payments tab (design/Cashbook) and Resellers (design/Workbook).
- Payments (cash book) uses the payments table: month selector, Money in / Money out / Balance, filter All / In / Out, list with in/out icons. Add sheet: Money in / Money out, amount (required), from/to, note, category chips (in: Customer payment, Reseller payment, COD from courier, Loan / investment, Other; out: Stock purchase, Parts, Courier, Shop rent, Salary, Bills, Other), paid by (Cash, JazzCash, Easypaisa, Bank). Edit and delete (soft) an entry.
- Resellers tab: list sorted by profit with search; tap → workbook: profit, units, payment due, month chips, their sales and bulk orders (date, model, customer, their price, sale, profit), Add sale (pre-filled reseller), Add bulk order (items with qty, unit buy, unit sale), Statement PDF (without profit) via share.
Done when: entries sync both ways and the reseller totals match the desktop workbook.
```

## Phase 8 — Polish and the installable APK
```
Phase 8: finish and ship.
- App icon and splash in the brand style (DH tile, accent gold), app name "Deal Heaven".
- Empty states, loading states, error messages in plain words; pull-to-refresh = sync; works fully offline and syncs when back online.
- Performance check with 3,000 sales; no frame drops in lists and the tab bar.
- Build an installable APK with EAS (preview profile). Give me the exact steps: expo.dev account, eas login, eas build, and how to install the APK on my phone.
- Write README.md in app/ with how to run, build, and switch from the test Supabase project to the real one.
```

---

## AI Studio prompt (web version, for trying the design)
```
Build a mobile-first React + TypeScript web app called "Deal Heaven" for a Chromebook resale business in Pakistan (money in PKR, "Rs 12,500").
Read the uploaded CLAUDE.md fully and match the uploaded design/*.dc.html screens exactly (inline styles are the exact look; {{c.x}} values come from the tok(mode, theme) function in CLAUDE.md; ignore the <sc-for>/<sc-if> template tags).
Screens: Lock (team PIN keypad), Home, Sales search, Invoice (Customer/Business copy), New sale, Payments due, Payments cash book (money in/out with an add sheet), Resellers + reseller workbook, Settings (Light/Dark/System, accents Gold/Emerald/Sapphire/Rose).
Bottom bar: floating round frosted-glass pill (backdrop-filter blur) with Home · Sales · Payments · Resellers and a round accent New-sale button; the active tab has a bubble (accent tint + outline) that slides with a spring and squashes while moving.
Data: use Supabase JS with the exact table and column names from CLAUDE.md (sales, wholesale_orders, wholesale_items, resellers, models, payments, users, audit_log). Sign in with the shop email/password (Supabase Auth). Do not create or alter tables. Never use a service-role key.
Staff users must never see buy price or profit. Invoice numbers created here use the prefix DHM-.
Start with sample data in memory so I can click through every screen, then add a Settings field to connect a Supabase URL + anon key.
```
