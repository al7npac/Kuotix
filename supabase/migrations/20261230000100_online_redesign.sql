-- Online-only redesign: fixed salaries, BNPL/loans, atomic RPCs, dolarapi rates and dashboard.

-- 1. Schema extensions -------------------------------------------------------
alter table public.profiles
  add column if not exists main_currency text not null default 'USD' check (main_currency in ('USD','VES','EUR')),
  add column if not exists default_rate_source text not null default 'bcv' check (default_rate_source in ('bcv','paralelo'));

alter table public.debts
  add column if not exists kind text not null default 'loan' check (kind in ('bnpl','loan')),
  add column if not exists platform text,
  add column if not exists down_payment numeric(14,2) not null default 0;

create table if not exists public.fixed_salaries (
  uuid uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  name text not null,
  amount numeric(14,2) not null check (amount > 0),
  currency text not null default 'USD' check (currency in ('USD','VES','EUR')),
  frequency text not null default 'monthly' check (frequency in ('weekly','biweekly','monthly')),
  pay_day int not null default 1 check (pay_day between 1 and 31),
  account text,
  active boolean not null default true,
  last_collected_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);
create index if not exists fixed_salaries_user_idx on public.fixed_salaries(user_id);

-- Deduplicate cached rates before enforcing one row per (currency, source)
delete from public.exchange_rates a
using public.exchange_rates b
where a.ctid < b.ctid and a.currency = b.currency and a.source = b.source;
create unique index if not exists exchange_rates_currency_source_uidx
  on public.exchange_rates(currency, source);

alter table public.fixed_salaries enable row level security;
drop policy if exists fixed_salaries_owner_device on public.fixed_salaries;
create policy fixed_salaries_owner_device on public.fixed_salaries for all
  using (auth.uid() = user_id and public.has_active_device())
  with check (auth.uid() = user_id and public.has_active_device());

-- 2. Rates: single source https://ve.dolarapi.com ----------------------------
create or replace function public.upsert_rates_from_dolarapi(p_rates jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_item jsonb;
  v_count int := 0;
  v_result jsonb;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  if jsonb_typeof(p_rates) <> 'array' then raise exception 'invalid_rates_payload'; end if;

  for v_item in select * from jsonb_array_elements(p_rates)
  loop
    if nullif(v_item->>'promedio','') is not null and (v_item->>'promedio')::numeric > 0 then
      insert into public.exchange_rates (currency, source, name, buy, sell, average, source_updated_at, fetched_at)
      values (
        upper(v_item->>'moneda'),
        lower(v_item->>'fuente'),
        v_item->>'nombre',
        nullif(v_item->>'compra','')::numeric,
        nullif(v_item->>'venta','')::numeric,
        (v_item->>'promedio')::numeric,
        nullif(v_item->>'fechaActualizacion','')::timestamptz,
        now()
      )
      on conflict (currency, source) do update set
        name = excluded.name,
        buy = excluded.buy,
        sell = excluded.sell,
        average = excluded.average,
        source_updated_at = excluded.source_updated_at,
        fetched_at = now(),
        updated_at = now();
      v_count := v_count + 1;
    end if;
  end loop;

  select coalesce(jsonb_agg(jsonb_build_object(
    'currency', r.currency, 'source', r.source, 'name', r.name,
    'buy', to_char(r.buy,'FM9999999999990.00000000'),
    'sell', to_char(r.sell,'FM9999999999990.00000000'),
    'average', to_char(r.average,'FM9999999999990.00000000'),
    'source_updated_at', r.source_updated_at, 'fetched_at', r.fetched_at
  ) order by r.currency, r.source), '[]'::jsonb)
  into v_result from public.exchange_rates r;

  return jsonb_build_object('updated', v_count, 'rates', v_result);
end; $$;

-- Keep cron backup idempotent (still calls ve.dolarapi.com only)
create or replace function public.ingest_rates_response()
returns integer language plpgsql security definer set search_path = public as $$
declare
  v_id bigint;
  v_status integer;
  v_content text;
  v_item jsonb;
  v_count integer := 0;
begin
  select value::bigint into v_id from public.app_configs where key = '_rates_request_id';
  if v_id is null then return 0; end if;
  select r.status_code, r.content into v_status, v_content
  from net._http_response r where r.id = v_id;
  if not found then return 0; end if;
  delete from public.app_configs where key = '_rates_request_id';

  if v_status = 200 and v_content is not null then
    for v_item in select * from jsonb_array_elements(v_content::jsonb)
    loop
      if (v_item->>'promedio')::numeric > 0 then
        insert into public.exchange_rates (currency, source, name, buy, sell, average, source_updated_at, fetched_at)
        values (
          coalesce(nullif(v_item->>'moneda',''), 'USD'),
          coalesce(nullif(v_item->>'fuente',''), 'unknown'),
          v_item->>'nombre',
          nullif(v_item->>'compra','')::numeric,
          nullif(v_item->>'venta','')::numeric,
          (v_item->>'promedio')::numeric,
          nullif(v_item->>'fechaActualizacion','')::timestamptz,
          now()
        )
        on conflict (currency, source) do update set
          name = excluded.name, buy = excluded.buy, sell = excluded.sell,
          average = excluded.average, source_updated_at = excluded.source_updated_at,
          fetched_at = now(), updated_at = now();
        v_count := v_count + 1;
      end if;
    end loop;
  end if;
  return v_count;
end; $$;

-- Helper: Bs per unit of currency from dolarapi cache
create or replace function public._bs_rate(p_currency text, p_source text default 'bcv')
returns numeric language sql stable set search_path = public as $$
  select case
    when upper(p_currency) = 'VES' then 1
    when upper(p_currency) = 'USD' and coalesce(p_source,'bcv') = 'paralelo'
      then coalesce((select average from public.exchange_rates where currency='USD' and source='paralelo'),
                    (select average from public.exchange_rates where currency='USD' and source='oficial'), 1)
    when upper(p_currency) = 'USD'
      then coalesce((select average from public.exchange_rates where currency='USD' and source='oficial'), 1)
    when upper(p_currency) = 'EUR'
      then coalesce((select average from public.exchange_rates where currency='EUR' and source='oficial'),
                    (select average from public.exchange_rates where currency='USD' and source='oficial'), 1)
    else 1
  end;
$$;

-- 3. Profile -----------------------------------------------------------------
create or replace function public.update_profile(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v_profile public.profiles;
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  update public.profiles set
    name = coalesce(nullif(trim(p_payload->>'name'),''), name),
    main_currency = coalesce(upper(nullif(p_payload->>'main_currency','')), main_currency),
    default_rate_source = coalesce(lower(nullif(p_payload->>'default_rate_source','')), default_rate_source)
  where user_id = auth.uid()
  returning * into v_profile;
  return jsonb_build_object(
    'user_id', v_profile.user_id, 'name', v_profile.name, 'email', v_profile.email,
    'role', v_profile.role, 'main_currency', v_profile.main_currency,
    'default_rate_source', v_profile.default_rate_source
  );
end; $$;

-- 4. Online transactions -----------------------------------------------------
create or replace function public.create_transaction(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_type text := lower(p_payload->>'type');
  v_currency text := upper(coalesce(p_payload->>'currency','USD'));
  v_amount numeric := round((p_payload->>'amount')::numeric, 2);
  v_rate numeric;
  v_tx public.transactions;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  if v_type not in ('income','expense') then raise exception 'invalid_transaction_type'; end if;
  if v_currency not in ('USD','VES','EUR') then raise exception 'invalid_currency'; end if;
  if v_amount <= 0 then raise exception 'invalid_amount'; end if;

  v_rate := coalesce((p_payload->>'rate_used')::numeric, public._bs_rate(v_currency, 'bcv'));
  if v_rate <= 0 then raise exception 'invalid_rate'; end if;

  insert into public.transactions (uuid,user_id,type,amount,currency,rate_used,category_uuid,note,occurred_at)
  values (
    coalesce(nullif(p_payload->>'uuid','')::uuid, gen_random_uuid()),
    v_user, v_type, v_amount, v_currency, v_rate,
    nullif(p_payload->>'category_uuid','')::uuid,
    nullif(p_payload->>'note',''),
    coalesce(nullif(p_payload->>'occurred_at','')::timestamptz, now())
  ) returning * into v_tx;

  return jsonb_build_object(
    'uuid', v_tx.uuid, 'type', v_tx.type,
    'amount', to_char(v_tx.amount,'FM9999999999990.00'),
    'currency', v_tx.currency,
    'rate_used', to_char(v_tx.rate_used,'FM9999999999990.00000000'),
    'category_uuid', v_tx.category_uuid, 'note', v_tx.note,
    'occurred_at', v_tx.occurred_at, 'created_at', v_tx.created_at
  );
end; $$;

create or replace function public.delete_transaction(p_uuid uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  update public.transactions set deleted_at = now(), updated_at = now()
  where uuid = p_uuid and user_id = auth.uid() and deleted_at is null;
  if not found then raise exception 'transaction_not_found'; end if;
  return jsonb_build_object('ok', true);
end; $$;

-- 5. Fixed salaries ----------------------------------------------------------
create or replace function public.list_fixed_salaries()
returns jsonb language plpgsql security definer set search_path = public as $$
declare v_result jsonb;
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  select coalesce(jsonb_agg(jsonb_build_object(
    'uuid', s.uuid, 'name', s.name,
    'amount', to_char(s.amount,'FM9999999999990.00'),
    'currency', s.currency, 'frequency', s.frequency,
    'pay_day', s.pay_day, 'account', s.account, 'active', s.active,
    'last_collected_at', s.last_collected_at
  ) order by s.active desc, s.created_at desc), '[]'::jsonb)
  into v_result from public.fixed_salaries s
  where s.user_id = auth.uid() and s.deleted_at is null;
  return v_result;
end; $$;

create or replace function public.save_fixed_salary(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_uuid uuid := nullif(p_payload->>'uuid','')::uuid;
  v_salary public.fixed_salaries;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  if nullif(trim(p_payload->>'name'),'') is null then raise exception 'invalid_salary_name'; end if;
  if (p_payload->>'amount')::numeric <= 0 then raise exception 'invalid_amount'; end if;

  if v_uuid is not null then
    update public.fixed_salaries set
      name = trim(p_payload->>'name'),
      amount = round((p_payload->>'amount')::numeric,2),
      currency = upper(coalesce(p_payload->>'currency','USD')),
      frequency = coalesce(p_payload->>'frequency','monthly'),
      pay_day = least(31, greatest(1, coalesce((p_payload->>'pay_day')::int, 1))),
      account = nullif(p_payload->>'account',''),
      active = coalesce((p_payload->>'active')::boolean, true)
    where uuid = v_uuid and user_id = v_user and deleted_at is null
    returning * into v_salary;
    if not found then raise exception 'salary_not_found'; end if;
  else
    insert into public.fixed_salaries (uuid,user_id,name,amount,currency,frequency,pay_day,account,active)
    values (
      coalesce(v_uuid, gen_random_uuid()), v_user, trim(p_payload->>'name'),
      round((p_payload->>'amount')::numeric,2),
      upper(coalesce(p_payload->>'currency','USD')),
      coalesce(p_payload->>'frequency','monthly'),
      least(31, greatest(1, coalesce((p_payload->>'pay_day')::int, 1))),
      nullif(p_payload->>'account',''),
      coalesce((p_payload->>'active')::boolean, true)
    ) returning * into v_salary;
  end if;

  return jsonb_build_object(
    'uuid', v_salary.uuid, 'name', v_salary.name,
    'amount', to_char(v_salary.amount,'FM9999999999990.00'),
    'currency', v_salary.currency, 'frequency', v_salary.frequency,
    'pay_day', v_salary.pay_day, 'account', v_salary.account, 'active', v_salary.active,
    'last_collected_at', v_salary.last_collected_at
  );
end; $$;

create or replace function public.delete_fixed_salary(p_uuid uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  update public.fixed_salaries set deleted_at = now(), updated_at = now()
  where uuid = p_uuid and user_id = auth.uid() and deleted_at is null;
  if not found then raise exception 'salary_not_found'; end if;
  return jsonb_build_object('ok', true);
end; $$;

create or replace function public.collect_salary(p_uuid uuid, p_rate_used numeric default null)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_salary public.fixed_salaries;
  v_rate numeric;
  v_tx jsonb;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  select * into v_salary from public.fixed_salaries
  where uuid = p_uuid and user_id = v_user and active and deleted_at is null;
  if not found then raise exception 'salary_not_found'; end if;

  v_rate := coalesce(p_rate_used, public._bs_rate(v_salary.currency, 'bcv'));
  v_tx := public.create_transaction(jsonb_build_object(
    'type', 'income', 'amount', to_char(v_salary.amount,'FM9999999999990.00'),
    'currency', v_salary.currency, 'rate_used', to_char(v_rate,'FM9999999999990.00000000'),
    'note', 'Sueldo: ' || v_salary.name
  ));
  update public.fixed_salaries set last_collected_at = now(), updated_at = now() where uuid = v_salary.uuid;
  return jsonb_build_object(
    'salary', (select public.list_fixed_salaries()),
    'transaction', v_tx
  );
end; $$;

-- 6. Debts: BNPL + loans with atomic linked transaction ----------------------
create or replace function public.create_debt(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_uuid uuid := coalesce((p_payload->>'uuid')::uuid, gen_random_uuid());
  v_debt public.debts;
  r record;
  v_total_payable numeric := 0;
  v_total_interest numeric := 0;
  v_installment_amount numeric := 0;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;

  insert into public.debts (
    uuid,user_id,direction,person_name,principal_amount,currency,interest_rate_percent,rate_base,interest_type,
    installments_count,periodicity,start_date,late_fee_percent,notes,kind,platform,down_payment
  ) values (
    v_uuid, v_user,
    p_payload->>'direction',
    p_payload->>'person_name',
    (p_payload->>'principal_amount')::numeric,
    upper(p_payload->>'currency'),
    coalesce((p_payload->>'interest_rate_percent')::numeric,0),
    coalesce(p_payload->>'rate_base','annual'),
    coalesce(p_payload->>'interest_type','fixed_balance'),
    (p_payload->>'installments_count')::int,
    coalesce(p_payload->>'periodicity','monthly'),
    (p_payload->>'start_date')::date,
    coalesce((p_payload->>'late_fee_percent')::numeric,0),
    nullif(p_payload->>'notes',''),
    coalesce(p_payload->>'kind','loan'),
    nullif(p_payload->>'platform',''),
    coalesce((p_payload->>'down_payment')::numeric,0)
  ) returning * into v_debt;

  for r in select * from public._calc_installments(v_debt.principal_amount, v_debt.interest_rate_percent, v_debt.rate_base, v_debt.interest_type, v_debt.installments_count, v_debt.periodicity, v_debt.start_date)
  loop
    insert into public.debt_installments (uuid,user_id,debt_uuid,number,due_date,amount,principal_component,interest_component,balance_after,status)
    values (gen_random_uuid(), v_user, v_debt.uuid, r.number, r.due_date, r.amount, r.principal_component, r.interest_component, r.balance_after, 'pending');
    v_total_payable := v_total_payable + r.amount;
    v_total_interest := v_total_interest + r.interest_component;
    if r.number = 1 then v_installment_amount := r.amount; end if;
  end loop;

  update public.debts set installment_amount=v_installment_amount, total_payable=round(v_total_payable,2), total_interest=round(v_total_interest,2), updated_at=now() where uuid=v_debt.uuid;
  return public.get_debt_detail(v_debt.uuid);
end; $$;

create or replace function public.get_debt_detail(p_debt_uuid uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_debt public.debts;
  v_installments jsonb;
  v_payments jsonb;
  v_next public.debt_installments;
  v_remaining numeric;
  v_paid_count int;
  v_status text;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  select * into v_debt from public.debts where uuid=p_debt_uuid and user_id=v_user and deleted_at is null;
  if not found then raise exception 'debt_not_found'; end if;

  select coalesce(sum(amount),0) into v_remaining from public.debt_installments where debt_uuid=v_debt.uuid and status in ('pending','late') and deleted_at is null;
  select count(*) into v_paid_count from public.debt_installments where debt_uuid=v_debt.uuid and status='paid' and deleted_at is null;
  select * into v_next from public.debt_installments where debt_uuid=v_debt.uuid and status in ('pending','late') and deleted_at is null order by due_date, number limit 1;

  v_status := case
    when v_next.uuid is null then 'Al día'
    when v_next.due_date < current_date then 'Atrasada'
    when v_next.due_date = current_date then 'Vence hoy'
    when v_next.due_date <= current_date + 7 then 'Vence en ' || (v_next.due_date-current_date)::text || ' días'
    else 'Al día' end;

  select coalesce(jsonb_agg(jsonb_build_object(
    'uuid', i.uuid,'number',i.number,'due_date',i.due_date,'amount',to_char(i.amount,'FM9999999999990.00'),
    'principal_component',to_char(i.principal_component,'FM9999999999990.00'),
    'interest_component',to_char(i.interest_component,'FM9999999999990.00'),
    'balance_after',to_char(i.balance_after,'FM9999999999990.00'),
    'status',i.status,'paid_at',i.paid_at,'late_fee_amount',to_char(i.late_fee_amount,'FM9999999999990.00')
  ) order by i.number),'[]'::jsonb) into v_installments
  from public.debt_installments i where i.debt_uuid=v_debt.uuid and i.deleted_at is null;

  select coalesce(jsonb_agg(jsonb_build_object(
    'uuid', p.uuid,'installment_uuid',p.installment_uuid,'amount',to_char(p.amount,'FM9999999999990.00'),
    'currency',p.currency,'rate_used',to_char(p.rate_used,'FM9999999999990.00000000'),'paid_at',p.paid_at,'notes',p.notes
  ) order by p.paid_at desc),'[]'::jsonb) into v_payments
  from public.debt_payments p where p.debt_uuid=v_debt.uuid and p.deleted_at is null;

  return jsonb_build_object(
    'uuid', v_debt.uuid,
    'kind', v_debt.kind,
    'platform', v_debt.platform,
    'direction', v_debt.direction,
    'person_name', v_debt.person_name,
    'currency', v_debt.currency,
    'installment_amount', to_char(v_debt.installment_amount,'FM9999999999990.00'),
    'interest_rate_percent', to_char(v_debt.interest_rate_percent,'FM9999999999990.0000'),
    'remaining_amount', to_char(round(v_remaining,2),'FM9999999999990.00'),
    'current_installment_number', coalesce(v_next.number, v_debt.installments_count),
    'installments_count', v_debt.installments_count,
    'progress_paid', v_paid_count,
    'status_label', v_status,
    'next_due_date', v_next.due_date,
    'principal_amount', to_char(v_debt.principal_amount,'FM9999999999990.00'),
    'down_payment', to_char(v_debt.down_payment,'FM9999999999990.00'),
    'rate_base', v_debt.rate_base,
    'interest_type', v_debt.interest_type,
    'periodicity', v_debt.periodicity,
    'start_date', v_debt.start_date,
    'late_fee_percent', to_char(v_debt.late_fee_percent,'FM9999999999990.0000'),
    'notes', v_debt.notes,
    'total_payable', to_char(v_debt.total_payable,'FM9999999999990.00'),
    'total_interest', to_char(v_debt.total_interest,'FM9999999999990.00'),
    'installments', v_installments,
    'payments', v_payments
  );
end; $$;

create or replace function public.pay_installment(p_debt_uuid uuid, p_installment_uuid uuid, p_payload jsonb default '{}'::jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_inst public.debt_installments;
  v_debt public.debts;
  v_amount numeric;
  v_currency text;
  v_rate numeric;
  v_debt_bs_rate numeric;
  v_pay_amount numeric;
  v_amount_in_debt numeric;
  v_diff numeric;
  v_payment jsonb;
  v_tx jsonb;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  perform public.apply_debt_late_fees();
  select * into v_debt from public.debts where uuid=p_debt_uuid and user_id=v_user;
  if not found then raise exception 'debt_not_found'; end if;
  select * into v_inst from public.debt_installments where uuid=p_installment_uuid and debt_uuid=p_debt_uuid and user_id=v_user;
  if not found then raise exception 'installment_not_found'; end if;
  if v_inst.status = 'paid' then raise exception 'installment_already_paid'; end if;

  v_currency := upper(coalesce(p_payload->>'currency', v_debt.currency));
  v_amount := coalesce((p_payload->>'amount')::numeric, v_inst.amount);
  v_pay_amount := round(v_amount,2);
  v_debt_bs_rate := public._bs_rate(v_debt.currency, 'bcv');
  if p_payload ? 'rate_used' and nullif(p_payload->>'rate_used','') is not null then
    v_rate := (p_payload->>'rate_used')::numeric;
  else
    v_rate := public._bs_rate(v_currency, 'bcv');
  end if;
  v_amount_in_debt := case when v_currency = v_debt.currency then v_pay_amount
    else round(v_pay_amount * v_rate / v_debt_bs_rate, 2) end;
  v_diff := round(v_inst.amount - v_amount_in_debt,2);
  if v_amount_in_debt + 0.05 < v_inst.amount then
    raise exception 'partial_payment_not_supported';
  end if;

  update public.debt_installments set status='paid', paid_at=coalesce((p_payload->>'paid_at')::timestamptz, now()), updated_at=now() where uuid=v_inst.uuid;
  insert into public.debt_payments (uuid,user_id,debt_uuid,installment_uuid,amount,currency,rate_used,paid_at,notes)
  values (gen_random_uuid(), v_user, v_debt.uuid, v_inst.uuid, v_pay_amount, v_currency, v_rate, coalesce((p_payload->>'paid_at')::timestamptz, now()), nullif(p_payload->>'notes',''))
  returning jsonb_build_object(
    'uuid', uuid, 'installment_uuid', installment_uuid,
    'amount', to_char(amount,'FM9999999999990.00'), 'currency', currency,
    'rate_used', to_char(rate_used,'FM9999999999990.00000000'), 'paid_at', paid_at, 'notes', notes
  ) into v_payment;

  v_tx := public.create_transaction(jsonb_build_object(
    'type', case when v_debt.direction = 'owed_by_me' then 'expense' else 'income' end,
    'amount', to_char(v_pay_amount,'FM9999999999990.00'),
    'currency', v_currency,
    'rate_used', to_char(v_rate,'FM9999999999990.00000000'),
    'note', case when v_debt.kind='bnpl'
      then 'Cuota ' || v_inst.number || ' ' || coalesce(v_debt.platform,'BNPL') || ' - ' || v_debt.person_name
      else 'Cuota préstamo - ' || v_debt.person_name end,
    'occurred_at', coalesce((p_payload->>'paid_at')::timestamptz, now())
  ));

  return jsonb_build_object('debt', public.get_debt_detail(v_debt.uuid), 'payment', v_payment, 'transaction', v_tx);
end; $$;

create or replace function public.create_bnpl_purchase(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_total numeric := round((p_payload->>'total_amount')::numeric, 2);
  v_initial numeric := greatest(0, round(coalesce((p_payload->>'down_payment')::numeric, 0), 2));
  v_currency text := upper(coalesce(p_payload->>'currency','USD'));
  v_rate numeric := coalesce((p_payload->>'rate_used')::numeric, public._bs_rate(v_currency,'bcv'));
  v_debt jsonb;
  v_tx jsonb := null;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  if v_total <= v_initial then raise exception 'invalid_bnpl_amount'; end if;
  if (p_payload->>'installments_count')::int < 1 then raise exception 'invalid_installments_count'; end if;

  v_debt := public.create_debt(jsonb_build_object(
    'direction', 'owed_by_me',
    'kind', 'bnpl',
    'platform', p_payload->>'platform',
    'person_name', nullif(trim(p_payload->>'item_name'),''),
    'principal_amount', to_char(round(v_total - v_initial,2),'FM9999999999990.00'),
    'down_payment', to_char(v_initial,'FM9999999999990.00'),
    'currency', v_currency,
    'interest_rate_percent', '0',
    'interest_type', 'none',
    'installments_count', (p_payload->>'installments_count')::int,
    'periodicity', coalesce(p_payload->>'periodicity','monthly'),
    'start_date', coalesce((p_payload->>'start_date')::date, current_date)
  ));

  if v_initial > 0 then
    v_tx := public.create_transaction(jsonb_build_object(
      'type', 'expense', 'amount', to_char(v_initial,'FM9999999999990.00'),
      'currency', v_currency, 'rate_used', to_char(v_rate,'FM9999999999990.00000000'),
      'note', 'Inicial ' || coalesce(p_payload->>'platform','BNPL') || ' - ' || coalesce(p_payload->>'item_name','')
    ));
  end if;
  return jsonb_build_object('debt', v_debt, 'transaction', v_tx);
end; $$;

create or replace function public.create_loan(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_direction text := p_payload->>'direction';
  v_currency text := upper(coalesce(p_payload->>'currency','USD'));
  v_amount numeric := round((p_payload->>'amount')::numeric, 2);
  v_rate numeric := coalesce((p_payload->>'rate_used')::numeric, public._bs_rate(v_currency,'bcv'));
  v_due_date date := coalesce((p_payload->>'due_date')::date, current_date + 30);
  v_debt jsonb;
  v_tx jsonb;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  if v_direction not in ('owed_by_me','owed_to_me') then raise exception 'invalid_direction'; end if;
  if v_amount <= 0 then raise exception 'invalid_amount'; end if;

  v_debt := public.create_debt(jsonb_build_object(
    'direction', v_direction,
    'kind', 'loan',
    'person_name', nullif(trim(p_payload->>'person_name'),''),
    'principal_amount', to_char(v_amount,'FM9999999999990.00'),
    'currency', v_currency,
    'interest_rate_percent', '0',
    'interest_type', 'none',
    'installments_count', 1,
    'periodicity', 'monthly',
    'start_date', (v_due_date - interval '1 month')::date,
    'notes', nullif(p_payload->>'notes','')
  ));

  v_tx := public.create_transaction(jsonb_build_object(
    'type', case when v_direction = 'owed_by_me' then 'income' else 'expense' end,
    'amount', to_char(v_amount,'FM9999999999990.00'),
    'currency', v_currency,
    'rate_used', to_char(v_rate,'FM9999999999990.00000000'),
    'note', case when v_direction = 'owed_by_me'
      then 'Préstamo recibido de ' else 'Préstamo otorgado a ' end || coalesce(p_payload->>'person_name','')
  ));
  return jsonb_build_object('debt', v_debt, 'transaction', v_tx);
end; $$;

-- 7. Single online dashboard snapshot ---------------------------------------
create or replace function public.get_dashboard()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_profile jsonb;
  v_rates jsonb;
  v_transactions jsonb;
  v_debts jsonb;
  v_salaries jsonb;
  v_upcoming jsonb;
  v_bcv numeric;
  v_month_income numeric := 0;
  v_month_expense numeric := 0;
  v_monthly_debt numeric := 0;
  v_balance_usd numeric := 0;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;

  select jsonb_build_object(
    'user_id', p.user_id, 'name', p.name, 'email', p.email, 'role', p.role,
    'main_currency', p.main_currency, 'default_rate_source', p.default_rate_source
  ) into v_profile from public.profiles p where p.user_id = v_user;
  if v_profile is null then raise exception 'profile_not_found'; end if;

  select coalesce(jsonb_agg(jsonb_build_object(
    'currency', r.currency, 'source', r.source, 'name', r.name,
    'buy', to_char(r.buy,'FM9999999999990.00000000'),
    'sell', to_char(r.sell,'FM9999999999990.00000000'),
    'average', to_char(r.average,'FM9999999999990.00000000'),
    'source_updated_at', r.source_updated_at, 'fetched_at', r.fetched_at
  ) order by r.currency, r.source), '[]'::jsonb)
  into v_rates from public.exchange_rates r;

  v_bcv := public._bs_rate('USD','bcv');

  select coalesce(jsonb_agg(jsonb_build_object(
    'uuid', t.uuid, 'type', t.type,
    'amount', to_char(t.amount,'FM9999999999990.00'),
    'currency', t.currency,
    'rate_used', to_char(t.rate_used,'FM9999999999990.00000000'),
    'category_uuid', t.category_uuid, 'note', t.note,
    'occurred_at', t.occurred_at, 'created_at', t.created_at
  ) order by t.occurred_at desc, t.created_at desc), '[]'::jsonb)
  into v_transactions
  from public.transactions t
  where t.user_id = v_user and t.deleted_at is null;

  select coalesce(sum(
    case when t.type='income' then 1 else -1 end * round(t.amount * t.rate_used / v_bcv, 2)
  ),0) into v_balance_usd
  from public.transactions t where t.user_id = v_user and t.deleted_at is null;

  select
    coalesce(sum(case when t.type='income' then round(t.amount * t.rate_used / v_bcv, 2) else 0 end),0),
    coalesce(sum(case when t.type='expense' then round(t.amount * t.rate_used / v_bcv, 2) else 0 end),0)
  into v_month_income, v_month_expense
  from public.transactions t
  where t.user_id = v_user and t.deleted_at is null
    and date_trunc('month', t.occurred_at) = date_trunc('month', now());

  v_debts := public.list_debts();
  v_salaries := public.list_fixed_salaries();

  select coalesce(jsonb_agg(jsonb_build_object(
    'debt_uuid', d.uuid,
    'installment_uuid', i.uuid,
    'title', case when d.kind='bnpl' then coalesce(d.platform,'BNPL') || ' - ' || d.person_name else d.person_name end,
    'kind', d.kind, 'platform', d.platform, 'direction', d.direction,
    'number', i.number, 'due_date', i.due_date,
    'days_left', (i.due_date - current_date),
    'amount', to_char(i.amount,'FM9999999999990.00'),
    'currency', d.currency,
    'amount_usd', to_char(round(i.amount * public._bs_rate(d.currency,'bcv') / v_bcv,2),'FM9999999999990.00')
  ) order by i.due_date, i.number), '[]'::jsonb)
  into v_upcoming
  from public.debt_installments i
  join public.debts d on d.uuid = i.debt_uuid
  where i.user_id = v_user and i.deleted_at is null and d.deleted_at is null
    and i.status in ('pending','late')
    and i.due_date <= current_date + 7;

  select coalesce(sum(round(i.amount * public._bs_rate(d.currency,'bcv') / v_bcv,2)),0)
  into v_monthly_debt
  from public.debt_installments i
  join public.debts d on d.uuid = i.debt_uuid
  where i.user_id = v_user and i.deleted_at is null and d.deleted_at is null
    and i.status in ('pending','late')
    and i.due_date between current_date and current_date + 30
    and d.direction = 'owed_by_me';

  return jsonb_build_object(
    'profile', v_profile,
    'rates', v_rates,
    'transactions', v_transactions,
    'debts', v_debts,
    'salaries', v_salaries,
    'upcoming', v_upcoming,
    'summary', jsonb_build_object(
      'balance_usd', to_char(round(v_balance_usd,2),'FM9999999999990.00'),
      'month_income_usd', to_char(round(v_month_income,2),'FM9999999999990.00'),
      'month_expense_usd', to_char(round(v_month_expense,2),'FM9999999999990.00'),
      'monthly_debt_usd', to_char(round(v_monthly_debt,2),'FM9999999999990.00'),
      'bcv_rate', to_char(v_bcv,'FM9999999999990.00000000'),
      'server_time', now()
    )
  );
end; $$;

-- 8. Remove offline sync RPCs (online-only architecture)
drop function if exists public.sync_push(jsonb, jsonb);
drop function if exists public.sync_pull(timestamptz);
