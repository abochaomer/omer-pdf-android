import subprocess, time, os
import uiautomator2 as u2
from PIL import Image, ImageChops, ImageStat

OUT = "shots"; os.makedirs(OUT, exist_ok=True)
def sh(c): return subprocess.run(c, shell=True, capture_output=True, text=True).stdout
d = u2.connect()
W, H = d.window_size()
log = open(f"{OUT}/log.txt", "w")
def note(*a):
    s = " ".join(str(x) for x in a); print(s); log.write(s + "\n"); log.flush()
def shot(name):
    time.sleep(1.5)
    for t in ["Wait", "Close app"]:
        if d(text=t).exists: d(text=t).click(); time.sleep(1); break
    d.screenshot(f"{OUT}/{name}.png"); return f"{OUT}/{name}.png"
def diff(a, b):
    A = Image.open(a).convert("L").crop((0, 300, W, H - 250)); B = Image.open(b).convert("L").crop((0, 300, W, H - 250))
    return round(ImageStat.Stat(ImageChops.difference(A, B)).mean[0], 2)

def run(pdf, tag):
    sh("adb shell am force-stop com.omer.pdf")
    sh(f"adb push .github/uitest/{pdf} /data/local/tmp/{pdf} && adb shell chmod 644 /data/local/tmp/{pdf}")
    sh(f"adb shell am start -a android.intent.action.VIEW -d file:///data/local/tmp/{pdf} -t application/pdf -n com.omer.pdf/.MainActivity")
    time.sleep(6)
    base = shot(f"{tag}_00_open")
    d.swipe(W * 0.5, H * 0.6, W * 0.5, H * 0.4, duration=0.9); s0 = shot(f"{tag}_00b_slow_drag_unzoomed")
    note(tag, "selection after slow drag at 100% (should be False):", d(textMatches="Copy|نسخ").exists)
    cx, cy = int(W * 0.13), int(H * 0.178)
    d.long_click(cx, cy, 1.0); time.sleep(1)
    note(tag, "long-press still selects (should be True):", d(textMatches="Copy|نسخ").exists)
    if d(textMatches="Copy|نسخ").exists: d(textMatches="Copy|نسخ").click(); time.sleep(2.5)
    base = shot(f"{tag}_00c_before_pinch")
    # pinch out around the first text lines
    cx, cy = int(W * 0.35), int(H * 0.2)
    d(className="android.widget.FrameLayout", instance=0).gesture((cx - 30, cy - 30), (cx + 30, cy + 30), (cx - 250, cy - 250), (cx + 250, cy + 250), steps=40)
    a = shot(f"{tag}_01_pinched"); note(tag, "pinch changed view:", diff(base, a))
    d.swipe(W * 0.8, H * 0.5, W * 0.3, H * 0.5, duration=0.5); b = shot(f"{tag}_02_drag_left"); note(tag, "drag left:", diff(a, b))
    d.swipe(W * 0.3, H * 0.5, W * 0.8, H * 0.5, duration=0.5); c = shot(f"{tag}_03_drag_right"); note(tag, "drag right:", diff(b, c))
    d.swipe(W * 0.5, H * 0.7, W * 0.5, H * 0.4, duration=0.5); e = shot(f"{tag}_04_drag_up"); note(tag, "drag up:", diff(c, e))
    d.swipe(W * 0.5, H * 0.4, W * 0.5, H * 0.7, duration=0.5); f = shot(f"{tag}_05_drag_down"); note(tag, "drag down:", diff(e, f))
    d.swipe(W * 0.7, H * 0.7, W * 0.3, H * 0.4, duration=0.5); g = shot(f"{tag}_06_drag_diag"); note(tag, "drag diagonal:", diff(f, g))
    d.swipe(W * 0.5, H * 0.75, W * 0.5, H * 0.3, duration=0.08); h = shot(f"{tag}_07_fling_up"); note(tag, "fling up:", diff(g, h))
    for i in range(6): d.swipe(W * 0.5, H * 0.8, W * 0.5, H * 0.2, duration=0.3)
    k = shot(f"{tag}_08_many_up"); note(tag, "after many drags up:", diff(h, k))
    note(tag, "selection bar visible (should be False):", d(textMatches="Copy|نسخ").exists)
    d.double_click(W // 2, H // 2, 0.08); shot(f"{tag}_09_reset")

run("test.pdf", "one")
run("test3.pdf", "three")
note("done")
