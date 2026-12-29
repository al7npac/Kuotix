-- Debt RPCs (recommended server-side logic)

create or replace function public._money(v numeric) returns numeric language sql immutable as $$ select round(v,2) $$;

create or replace function public._calc_installments(
  p_principal numeric,
  p_interest_rate_percent numeric,
  p_rate_base text,
  p_interest_type text,
  p_installments_count int,
  p_periodicity text,
  p_start_date date
) returns table(
  number int, due_date date, amount numeric, principal_component numeric, interest_component numeric, balance_after numeric
) language plpgsql immutable as $$
declare
  n int := p_installments_count;
  p numeric := round(p_principal,2);
  rate_pct numeric := coalesce(p_interest_rate_percent,0);
  rate numeric := rate_pct/100.0;
  periods_per_year numeric := case p_periodicity when 'monthly' then 12 when 'biweekly' then 26 when 'weekly' then 52 else 12 end;
  periods_per_month numeric := case p_periodicity when 'monthly' then 1 when 'biweekly' then 26.0/12.0 when 'weekly' then 52.0/12.0 else 1 end;
  r numeric := case when p_rate_base='monthly' then rate/periods_per_month else rate/periods_per_year end;
  payment numeric;
  bal numeric;
  i int;
  interest_part numeric;
  principal_part numeric;
  amount_part numeric;
  due date;
  total_interest numeric := 0;
  total_payable numeric := 0;
  time_years numeric;
begin
  if n < 1 then raise exception 'invalid_installments_count'; end if;

  if p_interest_type = 'none' or r = 0 then
    payment := round(p/n,2);
    bal := p;
    for i in 1..n loop
      due := case p_periodicity
        when 'monthly' then (p_start_date + make_interval(months=>i))::date
        when 'biweekly' then (p_start_date + (i*14))::date
        when 'weekly' then (p_start_date + (i*7))::date
        else (p_start_date + make_interval(months=>i))::date end;
      principal_part := case when i=n then round(bal,2) else payment end;
      amount_part := principal_part;
      bal := round(bal - principal_part,2);
      number:=i; due_date:=due; amount:=amount_part; principal_component:=principal_part; interest_component:=0; balance_after:=case when i=n then 0 else bal end;
      return next;
    end loop;
    return;
  end if;

  if p_interest_type = 'simple' then
    time_years := case when p_rate_base='monthly' then n/12.0 else n/periods_per_year end;
    total_interest := round(p * rate * time_years,2);
    total_payable := round(p + total_interest,2);
    payment := round(total_payable/n,2);
    bal := total_payable;
    for i in 1..n loop
      due := case p_periodicity
        when 'monthly' then (p_start_date + make_interval(months=>i))::date
        when 'biweekly' then (p_start_date + (i*14))::date
        when 'weekly' then (p_start_date + (i*7))::date
        else (p_start_date + make_interval(months=>i))::date end;
      amount_part := case when i=n then round(bal,2) else payment end;
      interest_part := case when i=n then round(total_interest - round(total_interest/n,2)*(n-1),2) else round(total_interest/n,2) end;
      principal_part := round(amount_part - interest_part,2);
      bal := round(bal - amount_part,2);
      number:=i; due_date:=due; amount:=amount_part; principal_component:=principal_part; interest_component:=interest_part; balance_after:=case when i=n then 0 else greatest(round(total_payable - (payment*i),2),0) end;
      if i=n then balance_after:=0; end if;
      return next;
    end loop;
    return;
  end if;

  -- fixed_balance (amortization-like used by project)
  payment := (p*r)/(1 - power(1+r, -n));
  payment := floor(payment*100)/100.0; -- floor to 2 decimals to match project assumption
  bal := p;
  for i in 1..n loop
    due := case p_periodicity
      when 'monthly' then (p_start_date + make_interval(months=>i))::date
      when 'biweekly' then (p_start_date + (i*14))::date
      when 'weekly' then (p_start_date + (i*7))::date
      else (p_start_date + make_interval(months=>i))::date end;
    interest_part := round(bal*r,2);
    principal_part := round(payment - interest_part,2);
    if i = n then
      principal_part := round(bal,2);
      amount_part := round(principal_part + interest_part,2);
      bal := 0;
    else
      amount_part := payment;
      bal := round(bal - principal_part,2);
      if bal < 0 then bal := 0; end if;
    end if;
    number:=i; due_date:=due; amount:=amount_part; principal_component:=principal_part; interest_component:=interest_part; balance_after:=bal;
    return next;
  end loop;
end; $$;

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
    uuid,user_id,direction,person_name,principal_amount,currency,interest_rate_percent,rate_base,interest_type,installments_count,periodicity,start_date,late_fee_percent,notes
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
    nullif(p_payload->>'notes','')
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
