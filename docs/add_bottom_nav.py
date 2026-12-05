from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageChops

OUT = Path(__file__).parent / "previews"
LABELS = ["对话", "文件", "语音", "部署", "我的"]
ACTIVE = (0, 82, 217)
INACTIVE = (134, 144, 156)
SOFT = (232, 241, 255)
WHITE = (255, 255, 255)
LINE = (229, 230, 235)

font_path = "/usr/share/fonts/opentype/noto/NotoSansCJK-Medium.ttc"
label_font = ImageFont.truetype(font_path, 23)
watermark_font = ImageFont.truetype(font_path, 26)

def add_nav(img: Image.Image, active: int) -> Image.Image:
    img = img.convert("RGB")
    w, h = img.size
    strip_h = 140
    d = ImageDraw.Draw(img)
    d.rectangle([0, h - strip_h, w, h], fill=WHITE)
    d.line([(0, h - strip_h), (w, h - strip_h)], fill=LINE, width=2)
    col = w / 5
    for i, label in enumerate(LABELS):
        cx = col * (i + 0.5)
        color = ACTIVE if i == active else INACTIVE
        box = (cx - 20, h - strip_h + 26, cx + 20, h - strip_h + 66)
        d.rounded_rectangle(box, radius=12, outline=color, width=3, fill=SOFT if i == active else WHITE)
        bb = d.textbbox((0, 0), label, font=label_font)
        tw = bb[2] - bb[0]
        d.text((cx - tw / 2, h - strip_h + 82), label, font=label_font, fill=color)
    return img

def compact(img: Image.Image) -> Image.Image:
    bg = Image.new("RGB", img.size, (243, 245, 248))
    diff = ImageChops.difference(img, bg).convert("L").point(lambda p: 255 if p > 12 else 0)
    nav_h = 140
    w, h = img.size
    top = diff.crop((0, 0, w, h - nav_h))
    bbox = top.getbbox()
    y0, y1 = 0, h - nav_h
    if bbox:
        y0 = max(0, bbox[1] - 24)
        y1 = min(h - nav_h, bbox[3] + 24)
    top_img = img.crop((0, y0, w, y1))
    out = Image.new("RGB", (w, top_img.height + nav_h), (243, 245, 248))
    out.paste(top_img, (0, 0))
    out.paste(img.crop((0, h - nav_h, w, h)), (0, top_img.height))
    return out

def add_watermark(img: Image.Image) -> Image.Image:
    img = img.convert("RGBA")
    overlay = Image.new("RGBA", img.size, (0, 0, 0, 0))
    tile = Image.new("RGBA", (620, 180), (0, 0, 0, 0))
    d = ImageDraw.Draw(tile)
    text = "Agent App · cvcxx000/agent-app · 演示预览"
    d.text(
        (18, 70), text, font=watermark_font,
        fill=(255, 255, 255, 82),
        stroke_width=2, stroke_fill=(15, 27, 45, 36),
    )
    tile = tile.rotate(27, expand=True, resample=Image.Resampling.BICUBIC)
    for y in range(-tile.height, img.height + tile.height, tile.height + 30):
        for x in range(-tile.width, img.width + tile.width, tile.width + 70):
            overlay.alpha_composite(tile, (x, y))
    return Image.alpha_composite(img, overlay).convert("RGB")

pages = {"chat": 0, "files": 1, "voice": 2, "deploy": 3, "me": 4}
for slug, active in pages.items():
    p = OUT / f"{slug}.png"
    img = Image.open(p)
    img = add_nav(img, active)
    img = compact(img)
    img = add_watermark(img)
    img.save(p, quality=95)
print("nav and watermark added to", len(pages), "previews")
