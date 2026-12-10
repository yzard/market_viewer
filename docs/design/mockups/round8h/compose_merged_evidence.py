#!/usr/bin/env python3
"""Round 8h §2: compose lots-r8h-merged-evidence-{cover|inner}-{zh|en}.png.

Usage: python3 -I compose_merged_evidence.py SHOTS_DIR OUT_DIR [--prefix lots-r8g]
SHOTS_DIR must hold {prefix}-edit-multilot-{vp}-{lang}.png and {prefix}-pnl-merged-{vp}-{lang}.png
(cover = 720x1752, inner = 1280x977, the captureReleaseFrame sizes). Crop boxes below are
for those sizes; if a fresh capture differs, re-measure the boxes (see round8h doc §2.3).
"""
import os, sys
from PIL import Image, ImageDraw, ImageFont

AMBER = (255, 179, 64)
BG = (0, 0, 0)
CARD = (28, 28, 30)
TEXT = (235, 235, 240)
SUB = (152, 152, 160)
FONT_ZH = "/usr/share/fonts/windows_fonts/msyh.ttc"   # any CJK sans works (Noto Sans CJK SC preferred)
FONT_EN = os.path.expanduser("~/.fonts/Roboto-Regular.ttf")
FONT_EN_MED = os.path.expanduser("~/.fonts/Roboto-Medium.ttf")

# (crop box, highlight box in source px) per viewport and language
GEOM = {
    "cover": {
        "zh": {
            "edit": ((0, 196, 720, 845), (18, 333, 702, 633)),
            "pnl":  ((0, 655, 720, 1130), (18, 823, 716, 921)),
        },
        "en": {
            "edit": ((0, 196, 720, 845), (18, 327, 702, 627)),
            "pnl":  ((0, 627, 720, 1102), (18, 795, 716, 892)),
        },
    },
    "inner": {
        "zh": {
            "edit": ((430, 110, 1270, 535), (439, 187, 1259, 354)),
            "pnl":  ((420, 270, 1280, 580), (424, 378, 1278, 434)),
        },
        "en": {
            "edit": ((430, 110, 1270, 535), (439, 184, 1259, 351)),
            "pnl":  ((420, 270, 1280, 580), (424, 368, 1278, 423)),
        },
    },
}

TEXTS = {
    "zh": {
        "edit": "编辑持仓 · NVDA 共 3 笔买入",
        "pnl": "盈亏 · 持仓明细 · 合并为 1 行",
        "calc": [
            ("数量", "100 + 40 + 20 = 160 股"),
            ("成本", "115.00×100 + 118.00×40 + 180.00×20"),
            ("", "= 11,500 + 4,720 + 3,600 = 19,820"),
            ("均价", "19,820 ÷ 160 = 123.875 → $123.88（四舍五入到分）"),
            ("开仓日期", "取最早一笔：2024/06/03"),
        ],
    },
    "en": {
        "edit": "Positions · 3 NVDA lots",
        "pnl": "P&L Holdings · merged into 1 NVDA row",
        "calc": [
            ("Shares", "100 + 40 + 20 = 160"),
            ("Cost", "115.00×100 + 118.00×40 + 180.00×20"),
            ("", "= 11,500 + 4,720 + 3,600 = 19,820"),
            ("Avg cost", "19,820 ÷ 160 = 123.875, rounds to $123.88"),
            ("Opened", "earliest lot, Jun 3, 2024 (2024/06/03)"),
        ],
    },
}


def font(lang, size, medium=False):
    if lang == "zh":
        return ImageFont.truetype(FONT_ZH, size)
    return ImageFont.truetype(FONT_EN_MED if medium else FONT_EN, size)


def panel(src, crop, box, title, lang, scale):
    img = Image.open(src).convert("RGB")
    d = ImageDraw.Draw(img)
    d.rounded_rectangle(box, radius=10, outline=AMBER, width=4)
    img = img.crop(crop)
    if scale != 1:
        img = img.resize((round(img.width * scale), round(img.height * scale)), Image.LANCZOS)
    head = 56
    out = Image.new("RGB", (img.width, img.height + head), BG)
    ImageDraw.Draw(out).text((16, 14), title, font=font(lang, 26, True), fill=AMBER)
    out.paste(img, (0, head))
    return out


def calc_card(lines, lang, width):
    # Roboto has no U+2192; the en strings avoid it. Labels in a fixed column, values left-aligned.
    # Auto-fit font size <= 24 px so no line clips against the right border of the card.
    measure = ImageDraw.Draw(Image.new("RGB", (1, 1)))
    size = 24
    while size > 14:
        f = font(lang, size)
        col = 40 + max(measure.textlength(k, font=f) for k, _ in lines) + 18
        if col + max(measure.textlength(v, font=f) for _, v in lines) <= width - 36:
            break
        size -= 1
    f = font(lang, size)
    col = 40 + max(measure.textlength(k, font=f) for k, _ in lines) + 18
    lh = round(size * 1.5)
    h = 28 + lh * len(lines) + 20
    card = Image.new("RGB", (width, h), BG)
    d = ImageDraw.Draw(card)
    d.rounded_rectangle((16, 4, width - 16, h - 4), radius=14, fill=CARD, outline=AMBER, width=2)
    for i, (k, v) in enumerate(lines):
        color = AMBER if i == 3 else TEXT
        d.text((40, 22 + i * lh), k, font=f, fill=SUB if i != 3 else AMBER)
        d.text((col, 22 + i * lh), v, font=f, fill=color)
    return card


def arrow(width, lang, horizontal=False):
    h = 44
    a = Image.new("RGB", (width, h), BG)
    d = ImageDraw.Draw(a)
    cx = width // 2
    d.line((cx, 4, cx, h - 12), fill=AMBER, width=4)
    d.polygon([(cx - 10, h - 16), (cx + 10, h - 16), (cx, h - 2)], fill=AMBER)
    return a


def compose(shots, out, prefix, vp, lang):
    g, t = GEOM[vp][lang], TEXTS[lang]
    edit = panel(f"{shots}/{prefix}-edit-multilot-{vp}-{lang}.png", *g["edit"], t["edit"], lang, 1)
    pnl = panel(f"{shots}/{prefix}-pnl-merged-{vp}-{lang}.png", *g["pnl"], t["pnl"], lang, 1)
    if vp == "cover":  # stacked: edit, arrow, calc, arrow, pnl
        w = 720
        calc = calc_card(t["calc"], lang, w)
        parts = [edit, arrow(w, lang), calc, arrow(w, lang), pnl]
        canvas = Image.new("RGB", (w, sum(p.height for p in parts) + 24), BG)
        y = 12
        for p in parts:
            canvas.paste(p, (0, y)); y += p.height
    else:  # side by side, calc full width below
        gap = 48
        w = edit.width + gap + pnl.width
        calc = calc_card(t["calc"], lang, w)
        top = max(edit.height, pnl.height)
        canvas = Image.new("RGB", (w, top + calc.height + 36), BG)
        canvas.paste(edit, (0, 12)); canvas.paste(pnl, (edit.width + gap, 12))
        d = ImageDraw.Draw(canvas)
        mid = 12 + 56 + 150
        x0, x1 = edit.width + 6, edit.width + gap - 6
        d.line((x0, mid, x1 - 10, mid), fill=AMBER, width=4)
        d.polygon([(x1 - 14, mid - 10), (x1 - 14, mid + 10), (x1, mid)], fill=AMBER)
        canvas.paste(calc, (0, top + 24))
    name = f"{out}/lots-r8h-merged-evidence-{vp}-{lang}.png"
    canvas = canvas.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    canvas.save(name, optimize=True)
    print(name, canvas.size, os.path.getsize(name))


if __name__ == "__main__":
    shots, out = sys.argv[1], sys.argv[2]
    prefix = sys.argv[sys.argv.index("--prefix") + 1] if "--prefix" in sys.argv else "lots-r8g"
    os.makedirs(out, exist_ok=True)
    for vp in ("cover", "inner"):
        for lang in ("zh", "en"):
            compose(shots, out, prefix, vp, lang)
