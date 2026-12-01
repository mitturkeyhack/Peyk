# PROJECT_MAP — Peyk

> Bu dosya projenin haritasıdır; her oturumun başında otomatik okunur. Kullanıcı artık ayrı dosya atmıyor.
> Oturum sonunda (önemli değişiklik olduysa) bu dosyayı güncelle ve commit mesajına `[skip ci]` ekleyerek gönder (APK derlemesi tetiklenmesin).

## 1. Proje Özeti ve Mimari
- **Amaç:** Arkadaş grupları için yerli, reklamsız mesajlaşma + arama uygulaması. Konumlandırma: **"Peyk: Arkadaşlarınla, sakin."** (gürültüsüz, kontrollü alan; vitrin özelliği: "Senin için" YZ özeti).
- **İstemci:** Android, Kotlin 2.4.21 + Jetpack Compose (BOM 2026.11.01), AGP 9.5.3 (dahili Kotlin), Gradle 9.9.3, compileSdk 37.2, minSdk 26, target 36, JVM 17. Paket `com.erkam.peyk`.
- **Sunucu:** Supabase `dhkhlptixkbyennclhji` (org "Afsudiyaliz", AB bölgesi): Postgres + RLS, Realtime, Storage, Edge Functions, pg_cron, pg_net. Aramalar LiveKit Cloud; bildirim FCM (Firebase `peyk-7f1a9`).
- **YZ:** Yazılı işler (özet, @asistan, asistana sor) → EVREN (`gemma-4-31b`, OpenAI uyumlu; Gemini yedek). Ses→yazı ve arama notu → yalnızca Gemini.
- **Akış:** Uygulama Supabase'e doğrudan (supabase-kt) yazar/okur; DB tetikleyicileri `push` fonksiyonunu çağırır → FCM; arama için `call-token` LiveKit jetonu verir. GitHub Actions derler → emülatörde test → GitHub Release.

## 2. Dizin ve Dosya Haritası
```
mitturkeyhack/Peyk (yerel: /home/claude/peyk; yerelde Android SDK yok → derleme ve test GitHub Actions'ta)
├─ .github/workflows/apk.yml      # build (imzalı APK + x86_64 test APK) → test (emülatör) → release v1.0.<run>
├─ ci/emu-test.sh                 # emülatörde giriş, sohbet, mesaj, görüntülü arama, sekmeler; ekran görüntüleri
├─ ci/ui.py                       # uiautomator yardımcı: metne/açıklamaya göre bul, dokun, uzun bas, has
├─ signing/peyk-release.jks.enc   # şifreli keystore (parola: GitHub secret PEYK_KEYSTORE_PASSWORD)
├─ app/build.gradle.kts           # BuildConfig (SUPABASE_URL/KEY, GOOGLE_WEB_CLIENT_ID, LIVEKIT_URL), imza, minify kapalı
├─ app/google-services.json       # Firebase yapılandırması
├─ app/src/main/
│  ├─ AndroidManifest.xml         # izinler, peyk://login deep link, servisler
│  ├─ res/drawable/ic_launcher_fg|mono.xml  # P3 simgesi (beyaz zemin, lapis P, turkuaz yörünge, altın uydu, %78 ölçek)
│  └─ java/com/erkam/peyk/
│     ├─ PeykApp.kt               # Application: bildirim kanalları, Prefs, son görülme, CallWatcher, Push token, resync (öne gelme/internet dönüşü)
│     ├─ CrashReporter.kt         # çökmeyi dosyaya yaz, sonraki açılışta crash_logs tablosuna gönder
│     ├─ MainActivity.kt          # oturum yönlendirme (Login/SetupProfile/App), arama katmanları, intent
│     ├─ data/Models.kt           # serileştirilebilir veri sınıfları
│     ├─ data/Backend.kt          # Supabase istemcisi + Repo (tüm veri işlemleri + önbellek okuma/yazma)
│     ├─ data/LocalCache.kt       # telefonda JSON önbellek: sohbet listesi + sohbet başına son 60 mesaj (gizli sohbet hariç)
│     ├─ call/Calls.kt            # CallWatcher (gelen arama), CallManager (LiveKit), CallService (ön plan)
│     ├─ push/Push.kt             # FCM servisi, Notifier, ReminderWorker, bildirim eylemleri
│     ├─ util/Util.kt, Audio.kt   # resim sıkıştırma/paylaşım; ses kaydı ve oynatma (1/1.5/2x)
│     └─ ui/
│        ├─ Nav.kt                # NavHost rotaları
│        ├─ theme/Theme.kt        # renkler, Plus Jakarta Sans, açık/koyu tema
│        ├─ common/Components.kt  # ortak bileşenler, zaman yardımcıları
│        ├─ auth/AuthScreens.kt   # e-posta OTP + Google girişi, profil kurulumu
│        ├─ home/HomeScreen.kt    # sekmeler, sohbet listesi, Kaçırdıkların, menü
│        ├─ home/ExtraScreens.kt  # yeni sohbet/grup, kaydedilenler, zamanlanmış, hatırlatıcı, QR, asistan
│        ├─ chat/ChatViewModel.kt # sohbet mantığı (realtime, geri al kuyruğu, medya, anket, arama başlatma)
│        ├─ chat/ChatScreen.kt    # sohbet ekranı, balonlar, turkuaz işlem menüsü, bahsetme seçici
│        ├─ calls/CallsUi.kt      # aramalar sekmesi, arama ekranı, gelen arama
│        └─ profile/ProfileScreens.kt # profil, düzenleme, okundu bilgisi ayarı
└─ supabase/functions/
   ├─ ai/index.ts                 # ask/summarize/assistant (EVREN), transcribe/call_note (Gemini); digest eylemi var ama uygulama KULLANMIYOR
   ├─ call-token/index.ts         # LiveKit AccessToken (oda = calls.room)
   └─ push/index.ts               # FCM v1; x-peyk-secret doğrulaması; sessiz bahsetme/sessize alma ayrımı
supabase/migrations/20261129_speed_and_digests.sql  # 3 indeks + digests tablosu
supabase/migrations/20261201_delivery_ticks_and_call_ringing.sql  # member_deliveries, mark_delivered, calls.rang_at, mark_call_ringing
Tasarım tuvali: claude.ai artifact 9819c70c-a6d1-453c-83ca-3ae4ffcd618c ("Peyk — Ön Tasarımlar"); yerel kopya /home/claude/peyk-design/project
```

## 3. Veri / Fonksiyon Şeması
- **Tablolar:** `profiles` · `read_receipt_allow` (okundu izin listesi) · `devices` (FCM token) · `conversations` (direct_key, secret_mode) · `conversation_members` (muted, pinned) · `member_reads` · `member_deliveries` (iletildi = çift gri tik; herkes görür) · `messages` (kind: text/image/video/voice/poll/assistant; transcript; expires_at; sender_id null = asistan) · `scheduled_messages` · `poll_options`, `poll_votes` · `saved_messages` · `calls` (status: ringing/active/ended/missed/assistant; `rang_at` = aranan telefon çaldı) · `call_rsvps` · `call_notes` · `crash_logs` · `digests` ("Senin için" denemesinden kaldı; şu an kullanılmıyor, ileride işe yarar).
- **RPC:** `open_direct`, `create_group`, `add_members`, `mark_read` (iletildi'yi de işaretler), `mark_all_read`, `mark_delivered(conv?)`, `mark_call_ringing(call)`, `my_conversations`, `get_push_secret`.
- **Tikler:** tek tik = sunucuda; çift gri = karşı telefona ulaştı (FCM mesajı/`sync`, inbox realtime, öne gelme/internet dönüşü → `mark_delivered`); çift mavi (0xFF9DE7FF) = okundu. Grup: "Görüldü N", yoksa herkese ulaştıysa çift gri. Tik bilgisi telefonda önbellekte (`ticks_dlv|read_*`). push fonksiyonu sessize alınmış üyelere bildirimsiz `type=sync` gönderir.
- **Oturum:** `Backend.myId` = oturumdaki kişi ya da `Prefs.lastUid` (internet yokken oturum yenilenemezse uygulama yine açılır; Root: Initializing/RefreshFailure + lastUid + profileReady → App). NotAuthenticated → lastUid silinir.
- **Zamanlı işler:** `dispatch_scheduled` (her dk), `purge_expired` (5 dk). **Tetikleyiciler:** `messages_push`, `calls_push` → pg_net → `push` fonksiyonu (Vault: `peyk_push_secret`).
- **Storage:** `media` (özel, imzalı URL), `avatars` (herkese açık).
- **İstemci akışı:** Ekran → ViewModel → `Repo` (Backend.kt) → Supabase; Realtime (messages, member_reads, poll_votes, calls) + typing broadcast → UI günceller. `Repo.ai(action,args)` → `ai` fonksiyonu. Açılışta sohbet listesi ve mesajlar önce telefondaki önbellekten gelir, sonra internetten güncellenir; `PeykApp.resync` uygulama öne gelince/internet dönünce listeyi ve açık sohbeti tamamlar. `Repo.callToken` → `CallManager.join` (LiveKit).
- **Edge secrets (dashboard'da):** EVREN_API_KEY, GEMINI_API_KEY, LIVEKIT_URL/API_KEY/API_SECRET, FIREBASE_SERVICE_ACCOUNT (hepsi eklendi).
- **Test hesapları:** test1@peyk.test (test_ali), test2@peyk.test (test_veli); parola keystore parolasından türetilir (CI içinde).

## 4. Alınan Kritik Kararlar ve Kurallar
- **Yanıt dili Türkçe;** kullanıcıya adım adım, tek adım tek mesaj anlat (anahtar/secret kurulumu gibi).
- **Tasarım onayı olmadan koda başlama.** Yeni ekranlar önce tasarım tuvaline eklenir. "Şimdilik güzel" ≠ onay. Kullanıcı açıkça "bunu kodla" demeden görünüm DEĞİŞMEZ; hız/sağlamlık işleri bile ekranı değiştirmemeli. (29.11'de onaysız sakin liste + Senin için kodlandı, kullanıcı beğenmedi, geri alındı.)
- Mevcut görünüm korunur: başlık "Peyk", arama kutusu, filtre çipleri (Tümü/Okunmamış/Gruplar/Sabitli), Kaçırdıkların kartı, alt menüde Sohbetler/Aramalar/Gruplar/Profil.
- **APK teslimi:** sadece doğrudan GitHub Releases linki (`.../releases/download/v1.0.N/Peyk-1.0.N.apk`), Actions zip değil.
- **Her APK önce emülatörde test edilir** (`emulator-test` prerelease'teki ekran görüntülerine bakılır), sonra link verilir.
- Minify/R8 kapalı (ktor/serialization çöküyordu). JitPack repo şart (LiveKit audioswitch).
- Keystore parolası asla tahmin edilmez/uydurulmaz; dosyadan/secret'tan okunur. `auth.users`'a doğrudan insert yapılmaz.
- Silme izsiz (Telegram gibi), seçili mesaj turkuaz (kutu/hale yok), header'da altın nokta ve yenile ikonu yok.
- Yön: **sakinlik + hız/sağlamlık önce.** Kanallar plandan çıkarıldı (gürültü). Durumlar, Peyk Web ertelendi.
- Şifreleme kararı: **A seçeneği** — her şey uçtan uca şifreli (Signal Protokolü + PQXDH, Keystore, AES-256 medya, LiveKit E2EE); asistan yalnızca kullanıcının seçip gönderdiği mesajları görür.
- SMS girişi planı: Supabase Send SMS Hook + yerli sağlayıcı (öneri İleti Merkezi; BTK başlık onayı gerekir).
- Tanıtım dili mütevazı: "küçük ekip, deneme aşaması"; WhatsApp'tan iyi iddiası yok.
- Kullanıcının Lifebox müziği kullanılmaz; tanıtım videosunda ElevenLabs ile üretilmiş özgün müzik var.

## 5. Mevcut Durum ve Sonraki Adım
- **Durum:** Son sürüm **v1.0.29** (01.12.2026). Emülatör testi (internetsiz açılış dahil) geçti; v1.0.27–29 küçük düzeltmeler (internet kontrolü yalnızca hiç ağ yoksa, internetsizde tikler üye listesi olmadan, CI gönder düğmesi "Gönder (basılı" ile bulunur — "Gönderildi" tikine dokunmasın). Tüm commitler push edildi.
- **v1.0.25–29 (kullanıcı istedi, 1 Aralık akşamı):** WhatsApp gibi tikler (tek/çift gri/çift mavi); internetsiz açılış düzeltildi (oturum süresi dolmuş + internet yok → artık giriş/splash'te kalmıyor, sohbetler önbellekten açılıyor; gönderirken internet yoksa metin kutuda kalır + "İnternet yok" uyarısı); arama: arayan "Aranıyor…" → karşı telefon çalınca "Çalıyor…"; kalite: 540p (800 kbps) + simulcast 180/360, BALANCED düşüş, ses 48 kbps, DTX kapalı, RED açık, donanım AEC/NS varsa kullanılıyor (eskiden kapalıydı). CI'da 14–17 numaralı internetsiz test ekranları var (saat 2 saat ileri alınıyor).
- **v1.0.24 (kullanıcı tasarımı onayladı, tuvalde "1 Aralık düzenlemeleri"):** Profil > Gönderimi geri al'a dokununca alttan Kapalı/3/5/10 sn seçim penceresi (`UndoSecondsSheet`). Gizli sohbet: göz simgesi tamamen kaldırıldı → avatarda turkuaz kilit rozeti (`Avatar(secret=)`, çevrimiçi noktası o zaman sağ üste geçer), başlıkta alt satır "Gizli sohbet · 24 saatte silinir" (dokununca `SecretInfoSheet`), turkuaz şerit kaldırıldı; menü/ayar simgeleri Lock. Hatalar: `Throwable.friendly()` + `NO_INTERNET` (util/Util.kt) — ham sunucu (Supabase) hata metni artık gösterilmez; girişte `NoInternetCard` + "Tekrar dene".
- **Kullanıcının notu:** "PK yazısı" (Peyk başlığı/yazısı) olduğu gibi kalsın, değiştirme.
- **Gözlem (düzeltilmedi, kullanıcıya soruldu):** tablette Profil sekmesi açılırken 4-5 sn siyah ekran.
- **Cihazdan test:** Kullanıcının Casper dizüstünde scrcpy var (İndirilenler\scrcpy-win64-v5.0.1). A35 hotspot yaydığı için kablosuz hata ayıklama açılmıyor; Galaxy Tab S10 FE (SM-X520) A35 hotspot'una bağlanıp `adb pair`/`adb connect` ile bağlanıyor, `scrcpy -s IP:PORT --max-size 1024`. Gizli sohbet ekranı FLAG_SECURE yüzünden yansıtmada siyah görünür (normal).
- **v1.0.21–22 (geri alındı):** onaysız sakin liste + "Senin için" kartı. Kullanıcı beğenmedi → v1.0.23'te görünüm eski haline döndü. Sunucuda `digests` tablosu ve ai/digest bilerek DURUYOR: kullanıcı "Senin için"i sevdi, "sonra ekleriz" dedi (29.11). Eklenecek zaman ve görünüm kullanıcıya sorulacak.
- **v1.0.23'teki görünmeyen düzeltmeler:** açılışta profil için internet beklenmiyor (Prefs `ready_<uid>`); internet yokken yanlışlıkla profil kurulum ekranına düşme hatası giderildi; sohbet listesi ve mesajlar önbellekten anında açılıyor; sohbet yükleme paralel, gereksiz `my_conversations` çağrısı kaldırıldı; liste yenileme internet yoksa 5 kez artan aralıkla tekrar deniyor; öne gelince/internet dönünce kaçan mesajlar tamamlanıyor; 3 eksik indeks eklendi; çıkışta önbellek siliniyor.
- **Test sohbeti:** Ali↔Veli sohbetine 6 örnek mesaj eklendi (halı saha, top, forma).
- **Tasarımı hazır, kodlanmadı (onay bekliyor):** Şifreleme (6 ekran), yeni özellikler (7 ekran), sakin yön (SakinListe, SeninIcin, BildirimOzeti, SessizSaatler, Tanitim1-3) — sakin tasarımlar için ikinci tur ileride.
- **Yol haritası (≈3 ay, Teknofest 2027):** Aralık: ✔ hız/sağlamlık; "Senin için" ileride eklenecek (kullanıcı fikri sevdi; ne zaman ve nasıl görüneceğini o söyleyecek). Ocak: sessiz saatler, özet bildirimi, ilk açılış tanıtımı; Teknofest başvurusu (Türkçe Doğal Dil İşleme yarışması, ardından Girişim Programı). Şubat+: uçtan uca şifreleme, rapor, demo.
- **Öğretim modu:** Her özellik yapılırken kodu sade dille anlat; 9 başlıklık müfredat (temeller → arayüz → durum → veri/SQL → API → YZ → şifreleme → git/test → yayın).
- **Sonraki ilk görev:** Kullanıcı v1.0.23'ü telefonda denesin. Sonra ne yapılacağını KULLANICIYA SOR; görünümle ilgili her iş için önce tasarım tuvalinde göster, açık onay al, sonra kodla.
