-- Deal Heaven — Payments (cash book): every rupee in and out.
-- Safe to run more than once. Supabase -> SQL Editor -> New query -> paste -> Run.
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
  deleted     integer default 0,
  srv_at      timestamptz not null default clock_timestamp()
);
create index if not exists payments_srv_at_idx on payments (srv_at);
create index if not exists payments_date_idx on payments (date);

-- server timestamp for sync (same as every other Deal Heaven table)
create or replace function dh_touch() returns trigger language plpgsql as $$
begin
  new.srv_at := clock_timestamp();
  return new;
end $$;
drop trigger if exists dh_touch on payments;
create trigger dh_touch before insert or update on payments for each row execute function dh_touch();

-- security: only the signed-in shop account, never the public key
alter table payments enable row level security;
drop policy if exists dh_auth on payments;
create policy dh_auth on payments for all to authenticated using (true) with check (true);
revoke all on payments from anon;
grant select, insert, update, delete on payments to authenticated;

notify pgrst, 'reload schema';
