// Peyk Asistan: özet, "Senin için", soru-cevap, sohbette @asistan, sesli mesajı yazıya çevirme, arama notu
import { createClient } from "npm:@supabase/supabase-js@2";
import { encodeBase64 } from "jsr:@std/encoding/base64";

const URL_ = Deno.env.get("SUPABASE_URL")!;
const ANON = Deno.env.get("SUPABASE_ANON_KEY")!;
const SERVICE = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const GEMINI = Deno.env.get("GEMINI_API_KEY");
const MODEL = Deno.env.get("GEMINI_MODEL") ?? "gemini-flash-latest";
const EVREN = Deno.env.get("EVREN_API_KEY");
const EVREN_URL = Deno.env.get("EVREN_BASE_URL") ?? "https://evren-llmapi.ssyz.org.tr/v1";
const EVREN_MODEL = Deno.env.get("EVREN_MODEL") ?? "gemma-4-31b";

/** Yazılı işler: EVREN varsa EVREN, yoksa Gemini */
async function chat(prompt: string, system: string, temperature = 0.4): Promise<string> {
  if (EVREN) {
    const r = await fetch(`${EVREN_URL}/chat/completions`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${EVREN}` },
      body: JSON.stringify({
        model: EVREN_MODEL, temperature, max_tokens: 2048, thinking: false,
        messages: [{ role: "system", content: system }, { role: "user", content: prompt }],
      }),
    });
    const d = await r.json().catch(() => ({}));
    if (!r.ok) {
      const code = d?.error?.code ?? d?.code ?? "";
      if (String(code).includes("terms")) throw new Error("EVREN kullanım şartları henüz kabul edilmemiş");
      if (r.status === 429) throw new Error("EVREN şu an yoğun, biraz sonra dene");
      if (!GEMINI) throw new Error(d?.error?.message ?? "EVREN cevap vermedi");
    } else {
      const t = String(d?.choices?.[0]?.message?.content ?? "").replace(/<think>[\s\S]*?<\/think>/g, "").trim();
      if (t) return t;
      if (!GEMINI) throw new Error("EVREN boş cevap verdi, tekrar dene");
    }
  }
  return gemini([{ text: prompt }], system);
}

const json = (o: unknown, status = 200) =>
  new Response(JSON.stringify(o), { status, headers: { "Content-Type": "application/json" } });

async function gemini(parts: unknown[], system: string): Promise<string> {
  if (!GEMINI) throw new Error(EVREN ? "Sesli mesajı yazıya çevirmek için Gemini anahtarı gerekli" : "Yapay zekâ anahtarı henüz eklenmedi");
  const r = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${MODEL}:generateContent?key=${GEMINI}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      systemInstruction: { parts: [{ text: system }] },
      contents: [{ role: "user", parts }],
      generationConfig: { temperature: 0.4, maxOutputTokens: 800 },
    }),
  });
  const d = await r.json();
  if (!r.ok) throw new Error(d?.error?.message ?? "Yapay zekâ hatası");
  return (d.candidates?.[0]?.content?.parts ?? []).map((p: { text?: string }) => p.text ?? "").join("").trim();
}

const SYSTEM = "Sen Peyk mesajlaşma uygulamasının yardımcısı 'Peyk Asistan'sın. Her zaman Türkçe, kısa, samimi ve net cevap ver. Emoji kullanma. Bilmediğin şeyi uydurma.";

Deno.serve(async (req) => {
  try {
    const auth = req.headers.get("Authorization") ?? "";
    const user = createClient(URL_, ANON, { global: { headers: { Authorization: auth } } });
    const admin = createClient(URL_, SERVICE);
    const { data: u } = await user.auth.getUser();
    if (!u?.user) return json({ error: "Giriş gerekli" }, 401);
    const me = u.user.id;
    const body = await req.json();
    const action = body.action as string;

    const names = async (ids: string[]) => {
      const { data } = await admin.from("profiles").select("id, display_name").in("id", ids.length ? ids : ["00000000-0000-0000-0000-000000000000"]);
      return Object.fromEntries((data ?? []).map((p) => [p.id, p.display_name || "Biri"]));
    };
    const transcript = (msgs: any[], nm: Record<string, string>) =>
      msgs.map((m) => {
        const who = m.sender_id ? nm[m.sender_id] ?? "Biri" : "Peyk Asistan";
        const txt = m.kind === "text" || m.kind === "assistant" ? m.body
          : m.kind === "voice" ? `[sesli mesaj] ${m.transcript ?? ""}`
          : m.kind === "poll" ? `[anket] ${m.body}` : `[${m.kind}]`;
        return `${who}: ${txt ?? ""}`;
      }).join("\n");

    if (action === "ask") {
      const text = await chat(String(body.prompt ?? ""), SYSTEM);
      return json({ text });
    }

    if (action === "summarize") {
      const conv = body.conversation_id;
      const { data: r } = await user.from("member_reads").select("last_read_at").eq("conversation_id", conv).eq("user_id", me).maybeSingle();
      const since = r?.last_read_at ?? "1970-01-01";
      const { data: msgs, error } = await user.from("messages").select("sender_id, kind, body, transcript, created_at")
        .eq("conversation_id", conv).gt("created_at", since).order("created_at", { ascending: true }).limit(300);
      if (error) return json({ error: "Sohbete erişim yok" }, 403);
      if (!msgs?.length) return json({ text: "Kaçırdığın yeni mesaj yok." });
      const nm = await names([...new Set(msgs.map((m) => m.sender_id).filter(Boolean))] as string[]);
      const text = await chat(`Aşağıdaki grup mesajlarını, okumayan biri için en fazla 3 kısa cümleyle özetle. Alınan kararları, saatleri ve kimin ne yapacağını öne çıkar.\n\n${transcript(msgs, nm)}`, SYSTEM);
      return json({ text });
    }

    if (action === "digest") {
      // "Senin için": okunmamış mesajlardan bu kişiye sorulanı, kararı ve ondan bekleneni çıkarır.
      const conv = body.conversation_id;
      let since = body.since as string | undefined;
      if (!since) {
        const { data: r } = await user.from("member_reads").select("last_read_at").eq("conversation_id", conv).eq("user_id", me).maybeSingle();
        since = r?.last_read_at ?? "1970-01-01";
      }
      const { data: msgs, error } = await user.from("messages").select("id, sender_id, kind, body, transcript, mentions, created_at")
        .eq("conversation_id", conv).gt("created_at", since).or(`sender_id.is.null,sender_id.neq.${me}`).order("created_at", { ascending: true }).limit(200);
      if (error) return json({ error: "Sohbete erişim yok" }, 403);
      const empty = { sorulan: [], karar: [], beklenen: [], ozet: "", count: 0 };
      if (!msgs?.length) return json({ text: JSON.stringify(empty) });
      const upto = msgs[msgs.length - 1].created_at;
      const { data: cached } = await admin.from("digests").select("upto, unread, data").eq("user_id", me).eq("conversation_id", conv).maybeSingle();
      if (cached && new Date(cached.upto).getTime() === new Date(upto).getTime() && cached.unread === msgs.length) {
        return json({ text: JSON.stringify(cached.data) });
      }
      const nm = await names([...new Set([me, ...msgs.map((m) => m.sender_id).filter(Boolean)])] as string[]);
      const { data: myProf } = await admin.from("profiles").select("display_name, username").eq("id", me).maybeSingle();
      const myName = myProf?.display_name || nm[me] || "Kullanıcı";
      const lines = msgs.map((m, i) => {
        const who = m.sender_id ? nm[m.sender_id] ?? "Biri" : "Peyk Asistan";
        const txt = m.kind === "text" || m.kind === "assistant" ? m.body
          : m.kind === "voice" ? `[sesli mesaj] ${m.transcript ?? ""}`
          : m.kind === "poll" ? `[anket] ${m.body}` : `[${m.kind}]`;
        const tag = (m.mentions ?? []).includes(me) ? " (seni etiketledi)" : "";
        return `[${i}] ${who}${tag}: ${txt ?? ""}`;
      }).join("\n");
      const prompt = `Okuyan kişi: ${myName}${myProf?.username ? ` (@${myProf.username})` : ""}. Aşağıda onun henüz okumadığı ${msgs.length} mesaj var.
Görevin: sadece ${myName} için önemli olanları çıkarmak. Sohbetin genel gürültüsünü atla.
- "sorulan": doğrudan ${myName}'a sorulan ve cevap bekleyen sorular (en fazla 2). Birebir sohbette karşı tarafın soruları ona sorulmuş sayılır.
- "karar": grupta kesinleşen plan/karar (saat, yer, tarih) (en fazla 2, kısa cümle).
- "beklenen": ${myName}'dan yapması istenen iş (en fazla 2, kimin istediğini parantezle yaz).
- "ozet": hiçbiri yoksa sohbeti tek kısa cümleyle özetle; varsa boş bırak.
Soru işaretiyle doğrudan ondan bir şey istenmişse (ör. "Topu sen getirir misin?") bu "sorulan"a girer; aynı şeyi "beklenen"e tekrar yazma.
Uydurma; mesajlarda yoksa listeyi boş bırak.
SADECE şu biçimde geçerli JSON döndür, başka hiçbir şey yazma:
{"sorulan":[{"no":3,"kim":"Ad","metin":"soru"}],"karar":["..."],"beklenen":["..."],"ozet":""}

Mesajlar:
${lines}`;
      const raw = await chat(prompt, "Sen bir mesaj özetleme aracısın. Türkçe yaz. Sadece istenen JSON'u döndür.", 0.2);
      let parsed: any = {};
      try {
        const t = raw.replace(/```json|```/g, "");
        parsed = JSON.parse(t.slice(t.indexOf("{"), t.lastIndexOf("}") + 1));
      } catch { parsed = { ozet: raw.slice(0, 200) }; }
      const arr = (x: unknown) => (Array.isArray(x) ? x : []);
      const data = {
        sorulan: arr(parsed.sorulan).slice(0, 2).map((q: any) => ({
          kim: String(q?.kim ?? ""), metin: String(q?.metin ?? ""),
          mid: typeof q?.no === "number" && msgs[q.no] ? msgs[q.no].id : null,
        })).filter((q: any) => q.metin),
        karar: arr(parsed.karar).slice(0, 2).map(String).filter(Boolean),
        beklenen: arr(parsed.beklenen).slice(0, 2).map(String).filter(Boolean),
        ozet: String(parsed.ozet ?? ""),
        count: msgs.length,
      };
      await admin.from("digests").upsert({ user_id: me, conversation_id: conv, upto, unread: msgs.length, data, created_at: new Date().toISOString() });
      return json({ text: JSON.stringify(data) });
    }

    if (action === "assistant") {
      const conv = body.conversation_id;
      const { data: msgs, error } = await user.from("messages").select("sender_id, kind, body, transcript, created_at")
        .eq("conversation_id", conv).order("created_at", { ascending: false }).limit(30);
      if (error) return json({ error: "Sohbete erişim yok" }, 403);
      const { data: mem } = await user.from("conversation_members").select("user_id").eq("conversation_id", conv);
      const nm = await names((mem ?? []).map((m) => m.user_id));
      const ctx = transcript((msgs ?? []).reverse(), nm);
      const asker = nm[me] ?? "Bir kullanıcı";
      const text = await chat(`Sohbetin son mesajları:\n${ctx}\n\n${asker} sana şunu sordu: ${body.prompt}\nGruptaki herkesin göreceği tek bir mesajla cevap ver.`, SYSTEM);
      await admin.from("messages").insert({ conversation_id: conv, sender_id: null, kind: "assistant", body: text });
      return json({ text });
    }

    if (action === "transcribe" || action === "call_note") {
      const { data: m, error } = await user.from("messages").select("id, conversation_id, media_path, kind, sender_id").eq("id", body.message_id).single();
      if (error || !m?.media_path) return json({ error: "Sesli mesaj bulunamadı" }, 404);
      const { data: file, error: dlErr } = await admin.storage.from("media").download(m.media_path);
      if (dlErr || !file) return json({ error: "Ses indirilemedi" }, 500);
      const b64 = encodeBase64(new Uint8Array(await file.arrayBuffer()));
      const text = await gemini([
        { inlineData: { mimeType: "audio/mp4", data: b64 } },
        { text: "Bu ses kaydını olduğu gibi Türkçe yazıya dök. Sadece söyleneni yaz, yorum ekleme." },
      ], "Sen bir ses yazıya dökme aracısın.");
      await admin.from("messages").update({ transcript: text }).eq("id", m.id);
      if (action === "call_note" && m.sender_id === me) {
        const { data: mem } = await admin.from("conversation_members").select("user_id").eq("conversation_id", m.conversation_id);
        const rows = (mem ?? []).filter((x) => x.user_id !== me).map((x) => ({ call_id: body.call_id ?? null, owner_id: x.user_id, caller_id: me, note: text }));
        if (rows.length) await admin.from("call_notes").insert(rows);
      }
      return json({ text });
    }

    return json({ error: "Bilinmeyen işlem" }, 400);
  } catch (e) {
    return json({ error: (e as Error).message ?? "Hata" }, 200);
  }
});
