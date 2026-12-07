-- Deal Heaven v2 — Supabase schema for full cloud sync (secured)
-- Syncs EVERYTHING: sales (retail invoices), wholesale orders + lines (wholesale invoices),
-- models, vendors, resellers, team logins, receipt/security settings and the activity log.
--
-- Safe to run more than once (also upgrades older versions of this script).
-- Supabase -> SQL Editor -> New query -> paste ALL of this -> Run.
--
-- Security: one Supabase project per shop. Only a signed-in user of THIS project can read or
-- write; the anon key alone gets nothing. Create the shop user under Authentication -> Users,
-- and turn OFF public sign-ups so nobody else can create an account.

-- ---------- tables ----------
create table if not exists models (
  id text primary key, name text, board text, vendor text,
  cpu text, ram text, screen text, touch text,
  buy_price numeric default 0, stock integer default 0,
  created_at text, updated_at text, deleted integer default 0
);

create table if not exists vendors (
  id text primary key, name text, city text, phone text, notes text,
  created_at text, updated_at text, deleted integer default 0
);

create table if not exists resellers (
  id text primary key, name text, city text, phone text, payout_due numeric default 0,
  created_at text, updated_at text, deleted integer default 0
);

create table if not exists sales (
  id text primary key, invoice_no text, model_name text, storage text, charger text, condition text,
  buy_price numeric default 0, sale_price numeric default 0, profit numeric default 0,
  customer_name text, phone text, city text, address text,
  order_type text, platform text, hunter text, reseller text,
  payment_method text, payment_status text, courier text, tracking_id text,
  status text, notes text, date text,
  created_at text, updated_at text, deleted integer default 0
);

create table if not exists wholesale_orders (
  id text primary key, order_no text, customer_name text, phone text, city text,
  status text, payment_status text, notes text, date text,
  created_at text, updated_at text, deleted integer default 0
);

create table if not exists wholesale_items (
  id text primary key, order_id text, model_name text,
  qty integer default 1, buy_price numeric default 0, sale_price numeric default 0
);

-- team logins (PINs are stored as salted scrypt hashes, never in plain text)
create table if not exists users (
  id text primary key, name text, pin_hash text, role text, permissions text,
  created_at text, updated_at text, deleted integer default 0
);

-- activity log (append-only)
create table if not exists audit_log (
  gid text primary key, user_id text, user_name text, action text, entity text,
  entity_id text, snapshot text, at text
);

-- payments / cash book: money in and out
create table if not exists payments (
  id          text primary key,
  kind        text not null default 'out' check (kind in ('in', 'out')),  -- in = money received, out = money paid
  amount      numeric not null default 0 check (amount >= 0),
  date        text,                 -- YYYY-MM-DD
  party       text,                 -- who paid you / who you paid (optional)
  category    text,                 -- Stock purchase, Courier, Rent, Salary, Reseller payment… (optional)
  method      text,                 -- Cash, JazzCash, Easypaisa, Bank (optional)
  reference   text,                 -- receipt / transaction no. (optional)
  notes       text,                 -- anything else (optional)
  sale_id     text,                 -- optional link to a sale
  order_id    text,                 -- optional link to a wholesale order
  created_by  text,                 -- user id from the app
  created_at  text,
  updated_at  text,
  deleted     integer default 0
);
create index if not exists payments_date_idx on payments (date);

-- settings shared by every device (receipt style/size, auto-lock)
create table if not exists app_settings (
  key text primary key, value text, updated_at text
);

-- ---------- columns added in later versions (Excel import: resellers, parts, quantities) ----------
alter table sales add column if not exists category text default 'chromebook';
alter table sales add column if not exists qty integer default 1;
alter table sales add column if not exists reseller_price numeric;
alter table sales add column if not exists reseller_profit numeric;
alter table sales add column if not exists display text;
alter table sales add column if not exists confirmation text;
alter table sales add column if not exists src text;
alter table wholesale_orders add column if not exists payment_method text;
alter table wholesale_orders add column if not exists hunter text;
alter table wholesale_orders add column if not exists src text;
alter table wholesale_items add column if not exists storage text;
alter table wholesale_items add column if not exists profit numeric;
alter table wholesale_items add column if not exists updated_at text;
alter table wholesale_items add column if not exists deleted integer default 0;
alter table resellers add column if not exists type text;
alter table resellers add column if not exists old_name text;

-- ---------- server timestamp on every row (sync pulls by this, so device clocks don't matter) ----------
create or replace function dh_touch() returns trigger language plpgsql as $$
begin
  new.srv_at := clock_timestamp();
  return new;
end $$;

-- ---------- per-table: timestamp column + trigger + index + security ----------
do $$
declare t text;
begin
  foreach t in array array['models','vendors','resellers','sales','wholesale_orders','wholesale_items',
                           'users','audit_log','app_settings','payments'] loop
    execute format('alter table %I add column if not exists srv_at timestamptz not null default clock_timestamp()', t);
    execute format('drop trigger if exists dh_touch on %I', t);
    execute format('create trigger dh_touch before insert or update on %I for each row execute function dh_touch()', t);
    execute format('create index if not exists %I on %I (srv_at)', t || '_srv_at_idx', t);

    execute format('alter table %I enable row level security', t);
    execute format('drop policy if exists dh_all on %I', t);
    execute format('drop policy if exists dh_auth on %I', t);
    execute format('create policy dh_auth on %I for all to authenticated using (true) with check (true)', t);
    execute format('revoke all on %I from anon', t);
    execute format('grant select, insert, update, delete on %I to authenticated', t);
  end loop;
end $$;

-- make the API see the new tables immediately
notify pgrst, 'reload schema';
