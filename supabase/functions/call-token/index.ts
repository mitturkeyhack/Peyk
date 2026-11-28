// LiveKit arama anahtarı: sadece aramanın sohbetindeki üyelere verilir
import { createClient } from "npm:@supabase/supabase-js@2";
import { AccessToken } from "npm:livekit-server-sdk@2";

const json = (o: unknown, status = 200) =>
  new Response(JSON.stringify(o), { status, headers: { "Content-Type": "application/json" } });

Deno.serve(async (req) => {
  const KEY = Deno.env.get("LIVEKIT_API_KEY");
  const SECRET = Deno.env.get("LIVEKIT_API_SECRET");
  const LK_URL = Deno.env.get("LIVEKIT_URL");
  if (!KEY || !SECRET || !LK_URL) return json({ error: "LiveKit ayarlı değil" }, 503);

  const user = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: req.headers.get("Authorization") ?? "" } },
  });
  const { data: u } = await user.auth.getUser();
  if (!u?.user) return json({ error: "Giriş gerekli" }, 401);

  const { call_id } = await req.json();
  const { data: call } = await user.from("calls").select("id, room, conversation_id").eq("id", call_id).maybeSingle();
  if (!call) return json({ error: "Arama bulunamadı" }, 404);

  const { data: prof } = await user.from("profiles").select("display_name").eq("id", u.user.id).maybeSingle();
  const at = new AccessToken(KEY, SECRET, { identity: u.user.id, name: prof?.display_name ?? "Peyk", ttl: "2h" });
  at.addGrant({ room: call.room, roomJoin: true, canPublish: true, canSubscribe: true, canPublishData: true });
  return json({ token: await at.toJwt(), url: LK_URL });
});
