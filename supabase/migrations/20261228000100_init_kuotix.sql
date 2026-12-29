-- Kuotix Supabase schema (migration from Laravel/PostgreSQL)
-- Apply in Supabase SQL editor or via supabase db push.

create extension if not exists pgcrypto;

-- Profiles (role)
create table if not exists public.profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  name text not null,
  email text not null,
  role text not null default 'user' check (role in ('owner','user')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.devices (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  uuid uuid not null unique,
  name text,
  model text,
  android_version text,
  app_version text,
  status text not null default 'pending' check (status in ('pending','active','blocked')),
  last_seen_at timestamptz,
  approved_at timestamptz,
  blocked_reason text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists devices_user_id_idx on public.devices(user_id);
create index if not exists devices_user_status_idx on public.devices(user_id,status);

create table if not exists public.exchange_rates (
  id bigint generated always as identity primary key,
  currency text not null,
  source text not null,
  name text,
  buy numeric(18,8),
  sell numeric(18,8),
  average numeric(18,8) not null,
  source_updated_at timestamptz,
  fetched_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists exchange_rates_currency_source_idx on public.exchange_rates(currency, source);

create table if not exists public.app_configs (
  key text primary key,
  value text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.categories (
  uuid uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  name text not null,
  kind text not null check (kind in ('income','expense')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists categories_user_updated_idx on public.categories(user_id, updated_at);
create index if not exists categories_user_kind_idx on public.categories(user_id, kind);

create table if not exists public.transactions (
  uuid uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  type text not null check (type in ('income','expense')),
  amount numeric(14,2) not null,
  currency text not null,
  rate_used numeric(18,8) not null default 1,
  category_uuid uuid references public.categories(uuid) on delete set null,
  note text,
  occurred_at timestamptz not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists transactions_user_updated_idx on public.transactions(user_id, updated_at);
create index if not exists transactions_user_occurred_idx on public.transactions(user_id, occurred_at);

create table if not exists public.debts (
  uuid uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  direction text not null check (direction in ('owed_by_me','owed_to_me')),
  person_name text not null,
  principal_amount numeric(14,2) not null,
  currency text not null,
  interest_rate_percent numeric(8,4) not null default 0,
  rate_base text not null default 'annual' check (rate_base in ('annual','monthly')),
  interest_type text not null default 'fixed_balance' check (interest_type in ('fixed_balance','simple','none')),
  installments_count int not null,
  periodicity text not null default 'monthly' check (periodicity in ('monthly','biweekly','weekly')),
  start_date date not null,
  late_fee_percent numeric(8,4) not null default 0,
  notes text,
  installment_amount numeric(14,2),
  total_payable numeric(14,2),
  total_interest numeric(14,2),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists debts_user_updated_idx on public.debts(user_id, updated_at);

create table if not exists public.debt_installments (
  uuid uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  debt_uuid uuid not null references public.debts(uuid) on delete cascade,
  number int not null,
  due_date date not null,
  amount numeric(14,2) not null,
  principal_component numeric(14,2) not null default 0,
  interest_component numeric(14,2) not null default 0,
  balance_after numeric(14,2) not null default 0,
  status text not null default 'pending' check (status in ('pending','paid','late')),
  paid_at timestamptz,
  late_fee_amount numeric(14,2) not null default 0,
  late_fee_applied_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  unique (debt_uuid, number)
);
create index if not exists debt_installments_user_debt_idx on public.debt_installments(user_id, debt_uuid);

create table if not exists public.debt_payments (
  uuid uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  debt_uuid uuid not null references public.debts(uuid) on delete cascade,
  installment_uuid uuid references public.debt_installments(uuid) on delete set null,
  amount numeric(14,2) not null,
  currency text not null,
  rate_used numeric(18,8) not null default 1,
  paid_at timestamptz not null default now(),
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists debt_payments_user_debt_idx on public.debt_payments(user_id, debt_uuid);

-- updated_at trigger
create or replace function public.set_updated_at()
returns trigger language plpgsql as $$
begin
  new.updated_at = now();
  return new;
end; $$;

do $$ begin
  if not exists (select 1 from pg_trigger where tgname='set_profiles_updated_at') then
    create trigger set_profiles_updated_at before update on public.profiles for each row execute function public.set_updated_at();
  end if;
  if not exists (select 1 from pg_trigger where tgname='set_devices_updated_at') then
    create trigger set_devices_updated_at before update on public.devices for each row execute function public.set_updated_at();
  end if;
end $$;

-- helper: current request device header
create or replace function public.request_device_uuid()
returns uuid language sql stable as $$
  select nullif((current_setting('request.headers', true)::json ->> 'x-device-uuid'), '')::uuid;
$$;

create or replace function public.is_owner()
returns boolean language sql stable security definer set search_path = public as $$
  select exists(select 1 from public.profiles p where p.user_id = auth.uid() and p.role = 'owner');
$$;

create or replace function public.has_active_device()
returns boolean language sql stable security definer set search_path = public as $$
  select exists(
    select 1 from public.devices d
    where d.user_id = auth.uid()
      and d.uuid = public.request_device_uuid()
      and d.status = 'active'
  );
$$;

-- RLS
alter table public.profiles enable row level security;
alter table public.devices enable row level security;
alter table public.exchange_rates enable row level security;
alter table public.app_configs enable row level security;
alter table public.categories enable row level security;
alter table public.transactions enable row level security;
alter table public.debts enable row level security;
alter table public.debt_installments enable row level security;
alter table public.debt_payments enable row level security;

-- profiles
drop policy if exists profiles_select_own on public.profiles;
create policy profiles_select_own on public.profiles for select using (auth.uid() = user_id);
drop policy if exists profiles_insert_own on public.profiles;
create policy profiles_insert_own on public.profiles for insert with check (auth.uid() = user_id);
drop policy if exists profiles_update_own on public.profiles;
create policy profiles_update_own on public.profiles for update using (auth.uid() = user_id);

-- devices
drop policy if exists devices_select_own_or_owner on public.devices;
create policy devices_select_own_or_owner on public.devices for select
  using (auth.uid() = user_id or public.is_owner());
drop policy if exists devices_insert_own on public.devices;
create policy devices_insert_own on public.devices for insert
  with check (auth.uid() = user_id);
drop policy if exists devices_update_own_or_owner on public.devices;
create policy devices_update_own_or_owner on public.devices for update
  using (auth.uid() = user_id or public.is_owner());

-- public readable config/rates
drop policy if exists exchange_rates_read on public.exchange_rates;
create policy exchange_rates_read on public.exchange_rates for select using (true);
drop policy if exists app_configs_read on public.app_configs;
create policy app_configs_read on public.app_configs for select using (true);

-- user data (requires active device)
drop policy if exists categories_owner_device on public.categories;
create policy categories_owner_device on public.categories for all
  using (auth.uid() = user_id and public.has_active_device())
  with check (auth.uid() = user_id and public.has_active_device());

drop policy if exists transactions_owner_device on public.transactions;
create policy transactions_owner_device on public.transactions for all
  using (auth.uid() = user_id and public.has_active_device())
  with check (auth.uid() = user_id and public.has_active_device());

drop policy if exists debts_owner_device on public.debts;
create policy debts_owner_device on public.debts for all
  using (auth.uid() = user_id and public.has_active_device())
  with check (auth.uid() = user_id and public.has_active_device());

drop policy if exists debt_installments_owner_device on public.debt_installments;
create policy debt_installments_owner_device on public.debt_installments for all
  using (auth.uid() = user_id and public.has_active_device())
  with check (auth.uid() = user_id and public.has_active_device());

drop policy if exists debt_payments_owner_device on public.debt_payments;
create policy debt_payments_owner_device on public.debt_payments for all
  using (auth.uid() = user_id and public.has_active_device())
  with check (auth.uid() = user_id and public.has_active_device());
