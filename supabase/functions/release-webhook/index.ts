import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-kuotix-signature",
};

function toHex(buffer: ArrayBuffer): string {
  return [...new Uint8Array(buffer)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function hmacSha256(secret: string, body: string): Promise<string> {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(body));
  return toHex(sig);
}

function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let out = 0;
  for (let i = 0; i < a.length; i++) out |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return out === 0;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405, headers: corsHeaders });

  const secret = Deno.env.get("RELEASE_WEBHOOK_SECRET") ?? "";
  if (!secret) return new Response(JSON.stringify({ error: "webhook_not_configured" }), { status: 503, headers: { ...corsHeaders, "Content-Type": "application/json" } });

  const raw = await req.text();
  const sigHeader = req.headers.get("x-kuotix-signature") ?? "";
  const expected = `sha256=${await hmacSha256(secret, raw)}`;
  if (!sigHeader || !timingSafeEqual(sigHeader, expected)) {
    return new Response(JSON.stringify({ error: "invalid_signature" }), { status: 401, headers: { ...corsHeaders, "Content-Type": "application/json" } });
  }

  const payload = JSON.parse(raw);
  const required = ["latest_version_name", "latest_version_code", "min_version_code"];
  for (const k of required) {
    if (payload[k] === undefined || payload[k] === null || payload[k] === "") {
      return new Response(JSON.stringify({ error: "missing_field", field: k }), { status: 422, headers: { ...corsHeaders, "Content-Type": "application/json" } });
    }
  }

  const supabase = createClient(
    Deno.env.get("SUPABASE_URL") ?? "",
    Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "",
  );

  const rows = [
    { key: "latest_version_name", value: String(payload.latest_version_name) },
    { key: "latest_version_code", value: String(payload.latest_version_code) },
    { key: "min_version_code", value: String(payload.min_version_code) },
    { key: "apk_url", value: payload.apk_url ? String(payload.apk_url) : null },
    { key: "apk_sha256", value: payload.apk_sha256 ? String(payload.apk_sha256) : null },
    { key: "release_notes", value: payload.notes ? String(payload.notes) : null },
    { key: "release_url", value: payload.release_url ? String(payload.release_url) : null },
  ];

  const { error } = await supabase.from("app_configs").upsert(rows, { onConflict: "key" });
  if (error) return new Response(JSON.stringify({ error: error.message }), { status: 500, headers: { ...corsHeaders, "Content-Type": "application/json" } });

  return new Response(JSON.stringify({ ok: true }), { headers: { ...corsHeaders, "Content-Type": "application/json" } });
});
