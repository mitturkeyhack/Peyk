// Bildirim gönderici: veritabanı tetikleyicisi çağırır, FCM ile telefonlara yollar
import { createClient } from "npm:@supabase/supabase-js@2";
import { importPKCS8, SignJWT } from "npm:jose@5";

const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
let cached: { token: string; exp: number } | null = null;
let secret: string | null = null;

async function googleToken(sa: any): Promise<string> {
  if (cached && cached.exp > Date.now() + 60_000) return cached.token;
  const key = await importPKCS8(sa.private_key, "RS256");
  const now = Math.floor(Date.now() / 1000);
  const jwt = await new SignJWT({ scope: "https://www.googleapis.com/auth/firebase.messaging" })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(sa.client_email).setSubject(sa.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now).setExpirationTime(now + 3600).sign(key);
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: jwt }),
  });
  const d = await r.json();
  cached = { token: d.access_token, exp: Date.now() + (d.expires_in ?? 3600) * 1000 };
  return cached.token;
}

async function sendTo(userIds: string[], data: Record<string, string>, sa: any) {
  if (!userIds.length) return;
  const { data: devs } = await admin.from("devices").select("token, user_id").in("user_id", userIds);
  if (!devs?.length) return;
  const access = await googleToken(sa);
  await Promise.all(devs.map(async (d) => {
    const r = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
      method: "POST",
      headers: { Authorization: `Bearer ${access}`, "Content-Type": "application/json" },
      body: JSON.stringify({ message: { token: d.token, data, android: { priority: "high", ttl: data.type === "call" ? "45s" : "86400s" } } }),
    });
    if (r.status === 404 || r.status === 400) {
      const t = await r.text();
      if (t.includes("UNREGISTERED") || t.includes("NOT_FOUND")) await admin.from("devices").delete().eq("token", d.token);
    }
  }));
}

const preview = (m: any) =>
  m.kind === "voice" ? "Sesli mesaj" : m.kind === "image" ? "Fotoğraf" : m.kind === "video" ? "Video"
  : m.kind === "poll" ? `Anket: ${m.body ?? ""}` : (m.body ?? "").slice(0, 300);

Deno.serve(async (req) => {
  if (!secret) secret = (await admin.rpc("get_push_secret")).data as string | null;
  if (!secret || req.headers.get("x-peyk-secret") !== secret) return new Response("yasak", { status: 403 });
  const raw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT");
  if (!raw) return new Response("firebase yok", { status: 200 });
  const sa = JSON.parse(raw);
  const { table, type, record } = await req.json();

  if (table === "messages" && type === "INSERT") {
    const m = record;
    const { data: conv } = await admin.from("conversations").select("kind, title").eq("id", m.conversation_id).single();
    const { data: members } = await admin.from("conversation_members").select("user_id, muted_until").eq("conversation_id", m.conversation_id);
    const sender = m.sender_id ? (await admin.from("profiles").select("display_name").eq("id", m.sender_id).single()).data?.display_name ?? "Biri" : "Peyk Asistan";
    const now = Date.now();
    const loud: string[] = [], quiet: string[] = [], sync: string[] = [];
    for (const mem of members ?? []) {
      if (mem.user_id === m.sender_id) continue;
      const mentioned = (m.mentions ?? []).includes(mem.user_id);
      const muted = mem.muted_until && new Date(mem.muted_until).getTime() > now;
      if (mentioned && m.silent_mention) quiet.push(mem.user_id);
      else if (muted && !mentioned) sync.push(mem.user_id); // bildirim yok, sadece "iletildi" için sessiz uyandırma
      else loud.push(mem.user_id);
    }
    const base = {
      type: "message", conversation_id: m.conversation_id,
      title: conv?.kind === "group" ? (conv?.title ?? "Grup") : sender, sender, body: preview(m),
    };
    await sendTo(loud, { ...base, silent: "false" }, sa);
    await sendTo(quiet, { ...base, silent: "true" }, sa);
    await sendTo(sync, { type: "sync", conversation_id: m.conversation_id }, sa);
  }

  if (table === "calls") {
    const c = record;
    const { data: members } = await admin.from("conversation_members").select("user_id").eq("conversation_id", c.conversation_id);
    const others = (members ?? []).map((x) => x.user_id).filter((id) => id !== c.started_by);
    if (type === "INSERT" && c.status === "ringing") {
      const { data: conv } = await admin.from("conversations").select("kind, title").eq("id", c.conversation_id).single();
      const caller = (await admin.from("profiles").select("display_name").eq("id", c.started_by).single()).data?.display_name ?? "Peyk";
      await sendTo(others, { type: "call", call_id: c.id, conversation_id: c.conversation_id, video: String(c.video), title: conv?.kind === "group" ? (conv?.title ?? "Grup araması") : caller }, sa);
    } else if (type === "UPDATE" && c.status !== "ringing") {
      await sendTo(others, { type: "call_end", call_id: c.id }, sa);
    }
  }
  return new Response("ok");
});
