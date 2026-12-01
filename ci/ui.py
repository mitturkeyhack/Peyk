#!/usr/bin/env python3
"""Emülatörde ekrandaki yazıya/etikete göre dokunma yardımcısı."""
import re, subprocess, sys, time, xml.etree.ElementTree as ET

LOG = "ci-out/ui-log.txt"

def log(msg):
    with open(LOG, "a") as f:
        f.write(msg + "\n")

def dump():
    subprocess.run(["adb", "shell", "rm", "-f", "/sdcard/ui.xml"], capture_output=True)
    r = subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True, text=True)
    out = subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
    if "<" not in out:
        log("dump başarısız: " + (r.stdout + r.stderr).strip()[:300])
        return None
    try:
        return ET.fromstring(out[out.find("<"):])
    except Exception as e:
        log("xml hatası: " + str(e))
        return None

def labels(root):
    return [((n.get("text") or "") + "|" + (n.get("content-desc") or "")).strip("|") for n in root.iter("node") if (n.get("text") or n.get("content-desc"))]

def find(label, tries=6):
    last = None
    for _ in range(tries):
        root = dump()
        if root is not None:
            # Önce birebir eşleşen (ör. "Gönder" düğmesi), yoksa içinde geçen ("Gönderildi" tikine takılmasın)
            nodes = list(root.iter("node"))
            exact = [n for n in nodes if label.lower() in ((n.get("text") or "").lower(), (n.get("content-desc") or "").lower())]
            partial = [n for n in nodes if label.lower() in ((n.get("text") or "") + "|" + (n.get("content-desc") or "")).lower()]
            for n in exact + partial:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                return (x1 + x2) // 2, (y1 + y2) // 2
            last = root
        time.sleep(1.5)
    try:
        log(f"'{label}' bulunamadı. Ekrandakiler: " + ", ".join(labels(last))[:800])
    except Exception:
        pass
    return None

if __name__ == "__main__":
    action, label = sys.argv[1], sys.argv[2]
    p = find(label)
    if not p:
        print(f"BULUNAMADI: {label}")
        sys.exit(1)
    x, y = p
    if action == "tap":
        subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)])
    elif action == "long":
        subprocess.run(["adb", "shell", "input", "swipe", str(x), str(y), str(x), str(y), "900"])
    print(f"{action}: {label} @ {x},{y}")
