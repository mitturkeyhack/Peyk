#!/usr/bin/env bash
# Peyk emülatör testi: kurar, açar, giriş yapar, ekranları gezer, ekran görüntüsü alır.
set -u
OUT=ci-out; mkdir -p $OUT
PKG=com.erkam.peyk
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "ekran: $1"; }
ui() { python3 ci/ui.py "$@" || echo "UYARI: $*" >> $OUT/uyarilar.txt; }

adb logcat -c
adb install -r -g app-test.apk || { echo "KURULUM HATASI" > $OUT/uyarilar.txt; exit 0; }
adb shell am start -n $PKG/.MainActivity
shot 01-acilis 10

SUPA=https://dhkhlptixkbyennclhji.supabase.co
KEY=sb_publishable_TSKGByByQcjLoa5F7FseeQ_bMDGErae
if [ -n "${TEST_SEED:-}" ]; then
  PW=$(printf '%s' "$TEST_SEED:peyk-test-1" | sha256sum | cut -c1-24)
  RESP=$(curl -s "$SUPA/auth/v1/token?grant_type=password" -H "apikey: $KEY" -H "Content-Type: application/json" \
    -d "{\"email\":\"test1@peyk.test\",\"password\":\"$PW\"}")
  AT=$(echo "$RESP" | python3 -c "import sys,json; print(json.load(sys.stdin).get('access_token',''))")
  RT=$(echo "$RESP" | python3 -c "import sys,json; print(json.load(sys.stdin).get('refresh_token',''))")
  if [ -n "$AT" ]; then
    adb shell am start -a android.intent.action.VIEW -d "'peyk://login#access_token=$AT&refresh_token=$RT&expires_in=3600&token_type=bearer&type=magiclink'" $PKG
    shot 02-sohbetler 10
    ui tap "Test Veli"; shot 03-sohbet 4
    # "Senin için" kartı (okunmamış mesaj çoksa çıkar)
    if python3 ci/ui.py has "Senin için" >/dev/null; then shot 03b-senin-icin 8; ui tap "Tamam, okudum"; sleep 2; fi
    ui tap "Mesaj yaz"; adb shell input text "Emulator%stesti"; ui tap "Gönder"; shot 04-geri-al 1
    shot 05-gonderildi 7
    ui long "Emulator testi"; shot 06-mesaj-islemleri 3
    adb shell input keyevent 4; sleep 2; ui tap "Geri"; shot 07-geri-donus 3
    for perm in CAMERA RECORD_AUDIO POST_NOTIFICATIONS; do adb shell pm grant com.erkam.peyk android.permission.$perm || true; done
    ui tap "Test Veli"; sleep 4; ui tap "Görüntülü arama"; shot 07b-goruntulu-arama 12
    ui tap "Aramayı bitir"; sleep 4; ui tap "Geri"; sleep 3
    python3 ci/ui.py has "Aramalar" >/dev/null || { adb shell input keyevent 4; sleep 3; }
    ui tap "Aramalar"; shot 08-aramalar 4
    ui tap "Profil"; shot 09-profil 4
    ui tap "Hesap ve gizlilik"; shot 10-okundu 4
    adb shell input keyevent 4; shot 11-profile-donus 3
    ui tap "Sohbetler"; sleep 2; ui tap "Menü"; shot 12-menu 3
    adb shell input keyevent 4
  else
    echo "Test hesabıyla giriş yapılamadı: $RESP" >> $OUT/uyarilar.txt
  fi
fi
# Simge: ana ekran ve uygulama çekmecesi
adb shell input keyevent 3; sleep 2
adb shell input swipe 360 1400 360 300 300; shot 13-simge 3
adb shell input keyevent 3
adb logcat -d -b crash > $OUT/cokme.txt
adb logcat -d '*:E' | grep -iE "peyk|AndroidRuntime|FATAL" | tail -200 > $OUT/hatalar.txt
for f in $OUT/*.txt; do [ -s "$f" ] || echo "(boş)" > "$f"; done
echo "bitti"
