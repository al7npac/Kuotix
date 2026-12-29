-- Scheduled rates refresh (pg_net + pg_cron) and signed release webhook (SQL RPC)

-- app_configs is publicly readable for release metadata only; internal secrets stay hidden by RLS.
drop policy if exists app_configs_read on public.app_configs;
create policy app_configs_read on public.app_configs for select
  using (key in (
    'latest_version_name', 'latest_version_code', 'min_version_code',
    'release_url', 'apk_url', 'apk_sha256', 'release_notes'
  ));

-- Current published release (v1.0.0)
insert into public.app_configs (key, value) values
  ('latest_version_name', '1.0.0'),
  ('latest_version_code', '10000'),
  ('min_version_code', '10000'),
  ('release_url', 'https://github.com/al7npac/Kuotix/releases/tag/v1.0.0'),
  ('apk_url', 'https://github.com/al7npac/Kuotix/releases/download/v1.0.0/app-release.apk'),
  ('apk_sha256', 'ce2e111e98efb10fa951434ef9603e9d5f2f8441f15a18e249c31a91e06969ce')
on conflict (key) do update set value = excluded.value, updated_at = now();

-- Signed release webhook: HMAC-SHA256 over canonical fields with shared secret stored in app_configs.
create or replace function public.release_webhook(p_payload jsonb, p_signature text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_secret text;
  v_message text;
  v_expected text;
begin
  select value into v_secret from public.app_configs where key = 'release_webhook_secret';
  if v_secret is null or v_secret = '' then
    raise exception 'webhook_not_configured';
  end if;

  v_message := concat_ws('|',
    p_payload->>'latest_version_name',
    p_payload->>'latest_version_code',
    p_payload->>'min_version_code',
    p_payload->>'apk_url',
    p_payload->>'apk_sha256'
  );
  v_expected := 'sha256=' || encode(extensions.hmac(v_message, v_secret, 'sha256'), 'hex');
  if p_signature is null or p_signature <> v_expected then
    raise exception 'invalid_signature';
  end if;

  insert into public.app_configs (key, value) values
    ('latest_version_name', p_payload->>'latest_version_name'),
    ('latest_version_code', p_payload->>'latest_version_code'),
    ('min_version_code', p_payload->>'min_version_code'),
    ('release_url', p_payload->>'release_url'),
    ('apk_url', p_payload->>'apk_url'),
    ('apk_sha256', p_payload->>'apk_sha256'),
    ('release_notes', p_payload->>'notes')
  on conflict (key) do update set value = excluded.value, updated_at = now();

  return jsonb_build_object('ok', true);
end; $$;

-- Rates refresh via pg_net async requests + pg_cron; no Edge Function deployment required.
create or replace function public.request_rates_refresh()
returns bigint language plpgsql security definer set search_path = public as $$
declare
  v_id bigint;
begin
  v_id := net.http_get(
    url => 'https://ve.dolarapi.com/v1/dolares',
    headers => jsonb_build_object('Accept', 'application/json'),
    timeout_milliseconds => 15000
  );
  insert into public.app_configs (key, value) values ('_rates_request_id', v_id::text)
  on conflict (key) do update set value = excluded.value, updated_at = now();
  return v_id;
end; $$;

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
  if v_id is null then
    return 0;
  end if;

  select r.status_code, r.content into v_status, v_content
  from net._http_response r where r.id = v_id;
  if not found then
    return 0; -- still pending; retry on next run
  end if;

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
        );
        v_count := v_count + 1;
      end if;
    end loop;
  end if;

  delete from net._http_response where id = v_id;
  delete from public.exchange_rates where fetched_at < now() - interval '7 days';
  return v_count;
end; $$;

create or replace function public.kuotix_rates_job()
returns integer language plpgsql security definer set search_path = public as $$
declare
  v_inserted integer;
begin
  v_inserted := public.ingest_rates_response();
  perform public.request_rates_refresh();
  return v_inserted;
end; $$;

do $$
begin
  if not exists (select 1 from cron.job where jobname = 'kuotix-rates-refresh') then
    perform cron.schedule('kuotix-rates-refresh', '*/15 * * * *', 'select public.kuotix_rates_job()');
  end if;
end $$;
