import subprocess, time, os, sys
import uiautomator2 as u2
from PIL import Image

OUT = "shots"; os.makedirs(OUT, exist_ok=True)
def sh(c): print("+", c); return subprocess.run(c, shell=True, capture_output=True, text=True).stdout
d = u2.connect()
W, H = d.window_size()
dens = int(sh("adb shell wm density").split(":")[-1].strip()) / 160.0
print("screen", W, H, "density", dens)
log = open(f"{OUT}/log.txt", "w")
def note(*a):
    s = " ".join(str(x) for x in a); print(s); log.write(s + "\n"); log.flush()

def shot(name):
    time.sleep(1.2)
    d.screenshot(f"{OUT}/{name}.png")

sh("adb push .github/uitest/test.pdf /data/local/tmp/test.pdf && adb shell chmod 644 /data/local/tmp/test.pdf")
sh("adb shell am start -a android.intent.action.VIEW -d file:///data/local/tmp/test.pdf -t application/pdf -n com.omer.pdf/.MainActivity")
time.sleep(6)
for t in ["Allow", "OK", "Skip", "تخطي", "موافق"]:
    if d(text=t).exists: d(text=t).click(); time.sleep(1)
shot("01_open")

def find_page():
    im = Image.open(f"{OUT}/01_open.png").convert("L"); w, h = im.size; px = im.load()
    cx = w // 2
    ys = [y for y in range(h) if px[cx, y] > 245]
    top, bot = min(ys), max(ys)
    my = (top + bot) // 2
    xs = [x for x in range(w) if px[x, my] > 245]
    return min(xs), top, max(xs), bot
L, T, R, B = find_page()
note("page box", L, T, R, B)
def P(nx, ny): return int(L + nx * (R - L)), int(T + ny * (B - T))

# 1) long-press a word
x, y = P(0.1167, 0.0968); d.long_click(x, y, 1.0); shot("02_long_press_quick")
# 2) drag the end handle (sits under the end of "quick") to the end of "lazy"
hx, hy = P(84.6 / 595.92, 88.2 / 842.88); hy += int(16 * dens)
ex, ey = P(258.0 / 595.92, 88.2 / 842.88); ey += int(16 * dens)
d.swipe(hx, hy, ex, ey, duration=0.6); shot("03_drag_handle")
btn = d(textMatches="Copy|نسخ")
note("copy button exists:", btn.exists)
if btn.exists:
    btn.click(); time.sleep(1); note("CLIPBOARD EN:", repr(d.clipboard))
shot("04_after_copy")
# 3) Arabic word, then select whole page and copy
x, y = P(0.820, 0.2427); d.long_click(x, y, 1.0); shot("05_long_press_arabic")
sa = d(textMatches="Select whole page|تحديد الصفحة كلها")
if sa.exists:
    sa.click(); shot("06_select_all")
    btn = d(textMatches="Copy|نسخ")
    if btn.exists: btn.click(); time.sleep(1); note("CLIPBOARD ALL:", repr(d.clipboard))
# 4) double-tap zoom on "quick", then back
if d(textMatches="Copy|نسخ").exists:
    d(description=None, className="android.widget.Button").exists
d.press("back") if False else None
x, y = P(0.1167, 0.0968); d.double_click(x, y, 0.08); shot("07_double_tap_zoom")
d.swipe(W * 0.3, H * 0.6, W * 0.7, H * 0.6, duration=0.6); shot("08_pan_right")
note("selection bar after sideways pan (should be False):", d(textMatches="Copy|نسخ").exists)
d.double_click(W // 2, H // 2, 0.08); shot("09_double_tap_reset")
# 5) pinch out / in in the middle of the page
root = d(className="android.widget.FrameLayout", instance=0)
root.pinch_out(percent=70, steps=30); shot("10_pinch_out")
d.swipe(W * 0.5, H * 0.75, W * 0.5, H * 0.35, duration=0.4); shot("11_scroll_while_zoomed")
root.pinch_in(percent=90, steps=30); shot("12_pinch_in")
# 6) long press on empty area -> nothing selected on blank? (whole page has text, choose far bottom)
note("done")
