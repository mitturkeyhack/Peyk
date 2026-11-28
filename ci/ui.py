#!/usr/bin/env python3
"""Emülatörde ekrandaki yazıya/etikete göre dokunma yardımcısı."""
import re, subprocess, sys, time, xml.etree.ElementTree as ET

def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    out = subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
    return ET.fromstring(out[out.find("<"):]) if "<" in out else None

def find(label, tries=6):
    for _ in range(tries):
        root = dump()
        if root is not None:
            for n in root.iter("node"):
                t = (n.get("text") or "") + "|" + (n.get("content-desc") or "")
                if label.lower() in t.lower():
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                    return (x1 + x2) // 2, (y1 + y2) // 2
        time.sleep(1.5)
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
