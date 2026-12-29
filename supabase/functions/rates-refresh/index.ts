import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const DOLAR_API = "https://ve.dolarapi.com/v1/dolares";

Deno.serve(async () => {
  const supabase = createClient(
    Deno.env.get("SUPABASE_URL") ?? "",
    Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "",
  );

  const res = await fetch(DOLAR_API, { headers: { "Accept": "application/json" } });
  if (!res.ok) {
    return new Response(JSON.stringify({ ok: false, status: res.status }), { status: 502, headers: { "Content-Type": "application/json" } });
  }
  const items = await res.json();
  const rows = (Array.isArray(items) ? items : []).map((it: any) => ({
    currency: "USD",
    source: String(it.fuente ?? "unknown"),
    name: it.nombre ?? null,
    buy: null,
    sell: null,
    average: Number(it.promedio),
    source_updated_at: it.fechaActualizacion ?? null,
    fetched_at: new Date().toISOString(),
  })).filter((r: any) => Number.isFinite(r.average) && r.average > 0);

  if (rows.length === 0) {
    return new Response(JSON.stringify({ ok: false, error: "no_rates" }), { status: 502, headers: { "Content-Type": "application/json" } });
  }

  const { error } = await supabase.from("exchange_rates").insert(rows);
  if (error) return new Response(JSON.stringify({ ok: false, error: error.message }), { status: 500, headers: { "Content-Type": "application/json" } });

  return new Response(JSON.stringify({ ok: true, inserted: rows.length }), { headers: { "Content-Type": "application/json" } });
});
