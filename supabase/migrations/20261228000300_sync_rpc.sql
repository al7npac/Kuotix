-- Sync RPCs (latest updated_at wins)

create or replace function public.sync_push(
  p_categories jsonb default '[]'::jsonb,
  p_transactions jsonb default '[]'::jsonb
) returns jsonb
language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_cat jsonb;
  v_tx jsonb;
  v_existing timestamptz;
  v_incoming timestamptz;
  v_deleted timestamptz;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;

  for v_cat in select * from jsonb_array_elements(coalesce(p_categories,'[]'::jsonb))
  loop
    v_incoming := (v_cat->>'updated_at')::timestamptz;
    select updated_at into v_existing from public.categories where uuid = (v_cat->>'uuid')::uuid;
    if v_existing is not null and v_existing >= v_incoming then
      continue;
    end if;
    v_deleted := nullif(v_cat->>'deleted_at','')::timestamptz;
    insert into public.categories (uuid,user_id,name,kind,updated_at,deleted_at,created_at)
    values (
      (v_cat->>'uuid')::uuid,
      v_user,
      v_cat->>'name',
      v_cat->>'kind',
      v_incoming,
      v_deleted,
      v_incoming
    )
    on conflict (uuid) do update set
      name = excluded.name,
      kind = excluded.kind,
      updated_at = excluded.updated_at,
      deleted_at = excluded.deleted_at
    where public.categories.user_id = v_user and public.categories.updated_at < excluded.updated_at;
  end loop;

  for v_tx in select * from jsonb_array_elements(coalesce(p_transactions,'[]'::jsonb))
  loop
    v_incoming := (v_tx->>'updated_at')::timestamptz;
    select updated_at into v_existing from public.transactions where uuid = (v_tx->>'uuid')::uuid;
    if v_existing is not null and v_existing >= v_incoming then
      continue;
    end if;
    v_deleted := nullif(v_tx->>'deleted_at','')::timestamptz;
    insert into public.transactions (uuid,user_id,type,amount,currency,rate_used,category_uuid,note,occurred_at,updated_at,deleted_at,created_at)
    values (
      (v_tx->>'uuid')::uuid,
      v_user,
      v_tx->>'type',
      (v_tx->>'amount')::numeric,
      v_tx->>'currency',
      coalesce((v_tx->>'rate_used')::numeric,1),
      nullif(v_tx->>'category_uuid','')::uuid,
      nullif(v_tx->>'note',''),
      (v_tx->>'occurred_at')::timestamptz,
      v_incoming,
      v_deleted,
      v_incoming
    )
    on conflict (uuid) do update set
      type=excluded.type,
      amount=excluded.amount,
      currency=excluded.currency,
      rate_used=excluded.rate_used,
      category_uuid=excluded.category_uuid,
      note=excluded.note,
      occurred_at=excluded.occurred_at,
      updated_at=excluded.updated_at,
      deleted_at=excluded.deleted_at
    where public.transactions.user_id = v_user and public.transactions.updated_at < excluded.updated_at;
  end loop;

  return jsonb_build_object('ok', true, 'server_time', now());
end; $$;

create or replace function public.sync_pull(p_since timestamptz default null)
returns jsonb
language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_categories jsonb;
  v_transactions jsonb;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  if not public.has_active_device() then raise exception 'device_blocked_or_inactive'; end if;

  select coalesce(jsonb_agg(jsonb_build_object(
    'uuid', c.uuid,
    'name', c.name,
    'kind', c.kind,
    'updated_at', c.updated_at,
    'deleted_at', c.deleted_at
  ) order by c.updated_at), '[]'::jsonb)
  into v_categories
  from public.categories c
  where c.user_id = v_user and (p_since is null or c.updated_at > p_since);

  select coalesce(jsonb_agg(jsonb_build_object(
    'uuid', t.uuid,
    'type', t.type,
    'amount', to_char(t.amount,'FM9999999999990.00'),
    'currency', t.currency,
    'rate_used', to_char(t.rate_used,'FM9999999999990.00000000'),
    'category_uuid', t.category_uuid,
    'note', t.note,
    'occurred_at', t.occurred_at,
    'updated_at', t.updated_at,
    'deleted_at', t.deleted_at
  ) order by t.updated_at), '[]'::jsonb)
  into v_transactions
  from public.transactions t
  where t.user_id = v_user and (p_since is null or t.updated_at > p_since);

  return jsonb_build_object(
    'server_time', now(),
    'categories', v_categories,
    'transactions', v_transactions
  );
end; $$;
