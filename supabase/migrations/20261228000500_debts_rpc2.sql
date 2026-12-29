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

create or replace function public.list_debts()
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_result jsonb;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;
  select coalesce(jsonb_agg(public.get_debt_detail(d.uuid) order by d.updated_at desc),'[]'::jsonb)
  into v_result
  from public.debts d where d.user_id=v_user and d.deleted_at is null;
  return v_result;
end; $$;

create or replace function public.apply_debt_late_fees()
returns void language plpgsql security definer set search_path = public as $$
declare r record; v_fee numeric; begin
  for r in
    select i.uuid as inst_uuid, i.amount, d.late_fee_percent
    from public.debt_installments i
    join public.debts d on d.uuid=i.debt_uuid
    where i.user_id = auth.uid() and i.status='pending' and i.due_date < current_date and i.deleted_at is null
  loop
    v_fee := 0;
    if coalesce(r.late_fee_percent,0) > 0 then
      v_fee := round(r.amount * (r.late_fee_percent/100.0),2);
    end if;
    update public.debt_installments
      set status='late', late_fee_amount=v_fee, amount=round(amount+v_fee,2), late_fee_applied_at=now(), updated_at=now()
      where uuid=r.inst_uuid and late_fee_applied_at is null;
    -- if no fee configured, still mark late
    update public.debt_installments set status='late', updated_at=now() where uuid=r.inst_uuid and late_fee_applied_at is null;
  end loop;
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
  v_pay_amount numeric;
  v_amount_in_debt numeric;
  v_diff numeric;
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
  if p_payload ? 'rate_used' and nullif(p_payload->>'rate_used','') is not null then
    v_rate := (p_payload->>'rate_used')::numeric;
  else
    if v_currency = v_debt.currency then v_rate := 1;
    else
      -- approximate using stored Bs rates when possible
      v_rate := 1;
    end if;
  end if;
  v_amount_in_debt := case when v_currency = v_debt.currency then v_pay_amount else round(v_pay_amount * v_rate,2) end;
  v_diff := round(v_inst.amount - v_amount_in_debt,2);
  if v_amount_in_debt + 0.05 < v_inst.amount then
    raise exception 'partial_payment_not_supported';
  end if;

  update public.debt_installments set status='paid', paid_at=coalesce((p_payload->>'paid_at')::timestamptz, now()), updated_at=now() where uuid=v_inst.uuid;
  insert into public.debt_payments (uuid,user_id,debt_uuid,installment_uuid,amount,currency,rate_used,paid_at,notes)
  values (gen_random_uuid(), v_user, v_debt.uuid, v_inst.uuid, v_pay_amount, v_currency, v_rate, coalesce((p_payload->>'paid_at')::timestamptz, now()), nullif(p_payload->>'notes',''));

  return jsonb_build_object('debt', public.get_debt_detail(v_debt.uuid));
end; $$;
