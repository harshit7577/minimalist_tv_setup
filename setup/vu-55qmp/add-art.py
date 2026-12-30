"""Turn pictures into TV wallpapers: add-art.py <picture>... (run with imgvenv/bin/python).
Crops to 1920x1080, darkens behind the clock and the dock, saves to theme/wallpapers/."""
import sys
from pathlib import Path
from PIL import Image, ImageOps
OUT = Path(__file__).parent / "theme/wallpapers"
W, H = 1920, 1080
shade = Image.new("L", (W, H))
px = shade.load()
for y in range(H):
    top = max(0.0, 1 - y / 330) * 0.45
    bottom = max(0.0, (y - 640) / (H - 640)) * 0.55
    v = int(255 * max(top, bottom))
    for x in range(W):
        px[x, y] = v
for name in sys.argv[1:]:
    im = ImageOps.fit(Image.open(name).convert("RGB"), (W, H), Image.LANCZOS)
    im = Image.composite(Image.new("RGB", (W, H), (4, 5, 10)), im, shade)
    stem = "".join(c if c.isalnum() else "-" for c in Path(name).stem)[:40]
    im.save(OUT / f"art-{stem}.jpg", quality=88, optimize=True)
    print("added", f"art-{stem}.jpg")
