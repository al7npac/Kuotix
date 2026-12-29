-- Kuotix Supabase RPC/functions

-- register profile on signup (trigger)
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  has_owner boolean;
  desired_role text;
begin
  select exists(select 1 from public.profiles where role='owner') into has_owner;
  desired_role := case when has_owner then 'user' else 'owner' end;
  insert into public.profiles (user_id, name, email, role)
  values (
    new.id,
    coalesce(new.raw_user_meta_data ->> 'name', split_part(new.email,'@',1)),
    coalesce(new.email,''),
    desired_role
  )
  on conflict (user_id) do nothing;
  return new;
end; $$;

do $$ begin
  if not exists (select 1 from pg_trigger where tgname='on_auth_user_created_kuotix') then
    create trigger on_auth_user_created_kuotix
      after insert on auth.users
      for each row execute function public.handle_new_user();
  end if;
end $$;

-- device registration (called after auth; uses auth.uid())
create or replace function public.register_device(
  p_device_uuid uuid,
  p_name text default null,
  p_model text default null,
  p_android_version text default null,
  p_app_version text default null
) returns public.devices
language plpgsql security definer set search_path = public as $$
declare
  v_user uuid := auth.uid();
  v_profile public.profiles;
  v_device public.devices;
  v_owner_exists boolean;
  v_status text;
  v_limit int := 3;
begin
  if v_user is null then raise exception 'not_authenticated'; end if;
  select * into v_profile from public.profiles where user_id = v_user;
  if v_profile.user_id is null then
    insert into public.profiles(user_id,name,email,role)
    select v_user, coalesce(u.raw_user_meta_data->>'name',split_part(u.email,'@',1)), coalesce(u.email,''), 'user'
    from auth.users u where u.id=v_user
    on conflict (user_id) do nothing;
    select * into v_profile from public.profiles where user_id = v_user;
  end if;

  select * into v_device from public.devices where uuid = p_device_uuid;
  if found then
    if v_device.user_id <> v_user then
      raise exception 'device_belongs_to_other_user';
    end if;
    update public.devices
      set name = coalesce(p_name,name),
          model = coalesce(p_model,model),
          android_version = coalesce(p_android_version,android_version),
          app_version = coalesce(p_app_version,app_version),
          last_seen_at = now(),
          updated_at = now()
      where uuid = p_device_uuid
      returning * into v_device;
    return v_device;
  end if;

  -- first owner device becomes active; others pending. Enforce limit for active/pending.
  if v_profile.role = 'owner' then
    select exists(select 1 from public.devices d join public.profiles p on p.user_id=d.user_id where p.role='owner' and d.status in ('active','pending')) into v_owner_exists;
    v_status := case when v_owner_exists then 'pending' else 'active' end;
  else
    v_status := 'pending';
  end if;

  if (select count(*) from public.devices where user_id=v_user and status in ('active','pending')) >= v_limit then
    raise exception 'device_limit_reached';
  end if;

  insert into public.devices (user_id, uuid, name, model, android_version, app_version, status, last_seen_at, approved_at)
  values (v_user, p_device_uuid, p_name, p_model, p_android_version, p_app_version, v_status, now(), case when v_status='active' then now() else null end)
  returning * into v_device;
  return v_device;
end; $$;

create or replace function public.admin_list_users()
returns table(id uuid, name text, email text, role text)
language sql security definer set search_path = public as $$
  select p.user_id, p.name, p.email, p.role
  from public.profiles p
  where public.is_owner()
  order by case when p.role='owner' then 0 else 1 end, p.name;
$$;

create or replace function public.admin_list_devices(p_user_id uuid)
returns setof public.devices
language sql security definer set search_path = public as $$
  select d.* from public.devices d
  where public.is_owner() and d.user_id = p_user_id
  order by d.created_at desc;
$$;

create or replace function public.admin_set_device_status(p_device_uuid uuid, p_status text, p_reason text default null)
returns public.devices
language plpgsql security definer set search_path = public as $$
declare v_device public.devices;
begin
  if not public.is_owner() then raise exception 'forbidden'; end if;
  if p_status not in ('active','blocked','pending') then raise exception 'invalid_status'; end if;
  update public.devices
    set status = p_status,
        blocked_reason = case when p_status='blocked' then p_reason else null end,
        approved_at = case when p_status='active' then coalesce(approved_at, now()) else approved_at end,
        updated_at = now()
    where uuid = p_device_uuid
    returning * into v_device;
  return v_device;
end; $$;
