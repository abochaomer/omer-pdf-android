import subprocess, time, os
import uiautomator2 as u2

OUT = "shots"; os.makedirs(OUT, exist_ok=True)
def sh(c): return subprocess.run(c, shell=True, capture_output=True, text=True).stdout
d = u2.connect()
W, H = d.window_size()
dens = int(sh("adb shell wm density").split(":")[-1].strip()) / 160.0
log = open(f"{OUT}/log.txt", "w")
def note(*a):
    s = " ".join(str(x) for x in a); print(s); log.write(s + "\n"); log.flush()
def shot(name):
    time.sleep(1.3)
    for t in ["Wait", "Close app"]:
        if d(text=t).exists: d(text=t).click(); time.sleep(1); break
    d.screenshot(f"{OUT}/{name}.png")
COPY = "Copy|نسخ"
PW, PH = 595.92, 842.88
sh("adb push .github/uitest/test.pdf /data/local/tmp/test.pdf && adb shell chmod 644 /data/local/tmp/test.pdf")

def open_doc():
    sh("adb shell am force-stop com.omer.pdf")
    sh("adb shell am start -a android.intent.action.VIEW -d file:///data/local/tmp/test.pdf -t application/pdf -n com.omer.pdf/.MainActivity")
    time.sleep(6)
L, T, R, B = 22, 265, 1057, 1730   # page box measured in the earlier runs (pixel_4)
def P(px, py): return (L + px / PW * (R - L), T + py / PH * (B - T))

def scenario(tag, zoom):
    open_doc(); shot(f"{tag}_00")
    fx, fy = P(69.5, 81.6)          # middle of "quick"
    def S(px, py):                  # page point -> screen point after zooming around (fx,fy)
        x, y = P(px, py); return (fx + (x - fx) * zoom, fy + (y - fy) * zoom)
    if zoom > 1:
        d.double_click(int(fx), int(fy), 0.08); shot(f"{tag}_01_zoomed")
    d.long_click(int(fx), int(fy), 1.0); shot(f"{tag}_02_word")
    knob = 0.5 * 32 * dens + 0.0  # knob centre below the glyph bottom (handle box is 32dp, knob ~ middle)
    # END handle: right edge of "quick" -> right edge of "brown"
    sx, sy = S(84.6, 88.2); ex, ey = S(122.9, 88.2)
    d.swipe(int(sx), int(sy + knob), int(ex), int(ey + knob), duration=0.8); shot(f"{tag}_03_end_dragged")
    # START handle: find the two blue knobs on screen, drag the left one to the right
    from PIL import Image
    im = Image.open(f"{OUT}/{tag}_03_end_dragged.png").convert("RGB"); px = im.load(); w, h = im.size
    pts = [(x, y) for y in range(250, h - 300, 3) for x in range(0, w, 3) if abs(px[x, y][0] - 0x3D) < 25 and abs(px[x, y][1] - 0x8B) < 25 and abs(px[x, y][2] - 0xFD) < 25]
    xs = sorted(set(p[0] for p in pts)); note(tag, "blue pixels:", len(pts))
    left = [p for p in pts if p[0] < (min(xs) + max(xs)) / 2]; right = [p for p in pts if p[0] >= (min(xs) + max(xs)) / 2]
    lx = sum(p[0] for p in left) / len(left); ly = max(p[1] for p in left) - 8 * dens
    rx = sum(p[0] for p in right) / len(right)
    note(tag, "knobs at", int(lx), int(ly), int(rx))
    d.swipe(int(lx), int(ly), int(lx + (rx - lx) * 0.6), int(ly), duration=0.8); shot(f"{tag}_04_start_dragged")
    if d(textMatches=COPY).exists:
        d(textMatches=COPY).click(); time.sleep(1)
        note(tag, "CLIPBOARD:", repr(d.clipboard), "(want the end of 'quick brown', shorter than it)")
    else:
        note(tag, "no selection bar!")

scenario("z1", 1.0)
scenario("z25", 2.5)
note("done")
