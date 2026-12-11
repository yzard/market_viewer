"""Generate round8b widget mockups (session column + sparkline always shown)."""
import math, random, sys, os

OUT = sys.argv[1]
MOON = '<path d="M13.6 10.2A6.2 6.2 0 0 1 5.8 2.4a6.4 6.4 0 1 0 7.8 7.8Z"/>'

THEMES = {
    'dark': dict(stage='radial-gradient(circle at 20% 15%, #232B3E 0%, #10131C 58%, #090B10 100%)', title='#C7C7CC',
                 card='#1C1C1E', shadow='inset 0 0 0 0.5px rgba(255,255,255,0.08),0 8px 22px rgba(0,0,0,0.45)',
                 text='#FFFFFF', sec='#8E8E93', div='#262628', night='#9E9BFF', red='#FF453A', green='#30D158',
                 capred='#E53830', capgreen='#249A42', pill='rgba(255,255,255,0.28)', guide='rgba(158,155,255,0.55)'),
    'light': dict(stage='radial-gradient(circle at 20% 15%, #DCE6F5 0%, #B9C8DE 58%, #9FB1CC 100%)', title='#1C1C1E',
                  card='#FFFFFF', shadow='inset 0 0 0 0.5px rgba(0,0,0,0.06),0 8px 22px rgba(30,40,60,0.22)',
                  text='#000000', sec='#6C6C70', div='#E5E5EA', night='#4338CA', red='#D70015', green='#248A3D',
                  capred='#D70015', capgreen='#248A3D', pill='rgba(0,0,0,0.20)', guide='rgba(67,56,202,0.45)'),
}

# symbol, company, regular price, regular %, session price or None, session %
ROWS = [
    ('VOO', 'Vanguard S&P 500 ETF', '669.37', -1.49, '668.42', -0.14),
    ('QQQ', 'Invesco QQQ Trust', '518.42', -1.82, '517.10', -0.25),
    ('IBKR', 'Interactive Brokers Group', '184.65', 1.24, None, None),
    ('AMZN', 'Amazon.com, Inc.', '226.19', -0.62, '226.80', 0.27),
    ('NVDA', 'NVIDIA Corporation', '137.65', 2.10, '138.07', 0.31),
    ('META', 'Meta Platforms, Inc.', '612.40', 0.88, '611.95', -0.07),
    ('GOOG', 'Alphabet Inc. Class C', '318.72', 0.41, '319.04', 0.10),
]

# Level specs: content (0 glyph+price+%, 1 glyph+price, 2 tinted price, 3 tinted whole-dollar),
# symbol sp, session sp, price sp, price LH, cap sp, cap w, cap h, spark w, spark h, g1, g2, g3, sessCol
S_LEVELS = {
    2: (2, 14, 10.5, 13, 15, 10, 48, 15.5, 28, 16, 4, 6, 6, 33),
    4: (2, 12, 9.5, 12, 14.5, 9, 40, 15, 28, 16, 2, 3, 3, 30),
    5: (2, 11, 9, 11, 13.5, 8.5, 35, 14, 24, 15, 2, 2, 3, 29),
    6: (3, 10.5, 9.5, 10.5, 13, 9, 33, 14, 20, 14, 2, 2, 3, 17),
}
def m_level(level, large, w):
    col = (68 if w >= 290 else 62) if large else (64 if w >= 290 else 60)
    cap = (64 if w >= 290 else 60) if large else (62 if w >= 290 else 58)
    sw = (58 if w >= 330 else 50) if large else (56 if w >= 330 else 48)
    sh = (21 if w >= 330 else 19) if large else (20 if w >= 330 else 18)
    p, lh, cf, ch = (14, 16, 11, 17) if large else (13.5, 15, 10.5, 15.5)
    sess = {0: 88, 1: 48}[level]
    return (level, 15, 11.5, p, lh, cf, cap, ch, sw, sh, 6, 8, 8, sess, col)

def fmt_pct(v):
    return ('+' if v > 0 else '−' if v < 0 else '') + f'{abs(v):.2f}%'

def spark(w, h, up, seed, t, gid):
    rnd = random.Random(seed)
    n = 24
    ys = [0.0]
    for _ in range(n - 1):
        ys.append(ys[-1] + rnd.uniform(-1, 1) + (0.35 if up else -0.35))
    lo, hi = min(ys), max(ys)
    pad = 2.5
    pts = [(1 + i * (w - 2) / (n - 1), h - pad - (y - lo) / (hi - lo or 1) * (h - 2 * pad)) for i, y in enumerate(ys)]
    c = t['green'] if up else t['red']
    line = ' '.join(f'{"M" if i == 0 else "L"}{x:.2f},{y:.2f}' for i, (x, y) in enumerate(pts))
    base = pts[0][1]
    return (f'<svg width="{w}" height="{h}" style="display:block"><defs><linearGradient id="{gid}" x1="0" y1="0" x2="0" y2="1">'
            f'<stop offset="0%" stop-color="{c}" stop-opacity="0.26"/><stop offset="100%" stop-color="{c}" stop-opacity="0"/></linearGradient></defs>'
            f'<line x1="1" y1="{base:.1f}" x2="{w-1}" y2="{base:.1f}" stroke="{t["sec"]}" stroke-opacity="0.6" stroke-width="0.9" stroke-dasharray="1.5 2"/>'
            f'<path d="{line} L{w-1},{h} L1,{h} Z" fill="url(#{gid})"/>'
            f'<path d="{line}" fill="none" stroke="{c}" stroke-width="{1.1 if w < 30 else 1.3}" stroke-linecap="round" stroke-linejoin="round"/></svg>')

def session_html(row, content, sp, t):
    sym, comp, reg, regp, sprice, spct = row
    if sprice is None:
        return ''
    if content == 3:
        return f'<span style="color:{t["night"]}">{round(float(sprice)):d}</span>'
    if content == 2:
        return f'<span style="color:{t["night"]}">{sprice}</span>'
    g = sp * 0.8
    s = (f'<svg width="{g:.1f}" height="{g:.1f}" viewBox="0 0 16 16" fill="{t["night"]}" style="display:inline-block;vertical-align:-0.5px">{MOON}</svg>'
         f'<span style="color:{t["sec"]};margin-left:2px">{sprice}</span>')
    if content == 0:
        s += f'<span style="color:{t["red"] if spct < 0 else t["green"]};margin-left:3px">{fmt_pct(spct)}</span>'
    return s

def widget(t, w, h, size, level, rows, row_h, n_rows, foot, guides, top_pad, inset, gid_base, header=False):
    if size == 'S':
        content, ss, se, pr, plh, cf, capw, caph, sw, sh, g1, g2, g3, scol = S_LEVELS[level]
        col = max(capw, 0)
    else:
        content, ss, se, pr, plh, cf, capw, caph, sw, sh, g1, g2, g3, scol, col = m_level(level, size == 'L', w)
    body = []
    if header:
        body.append(f'<div class="hdr" style="height:25px"><span style="font-size:14.5px;font-weight:700;color:{t["text"]}">Stocks</span>'
                    f'<span style="font-size:14.5px;font-weight:600;color:{t["sec"]};margin-left:5px">Dec 7</span><span style="flex:1"></span>'
                    f'<span class="pill" style="background:{t["night"]}29;color:{t["night"]}"><svg width="8" height="8" viewBox="0 0 16 16" fill="{t["night"]}" style="display:block">{MOON}</svg>Overnight</span>'
                    f'<span class="tnum" style="font-size:10px;font-weight:500;color:{t["sec"]};margin-left:6px">Sun 10:48 PM</span>'
                    f'<span style="font-size:12px;color:{t["sec"]};margin-left:6px">↻</span></div>'
                    f'<div style="height:0.5px;background:{t["div"]};margin-bottom:2px"></div>')
    inner_rows = []
    for i, row in enumerate(rows[:n_rows]):
        sym, comp, reg, regp, sprice, spct = row
        up = regp > 0
        sess = session_html(row, content, se, t)
        sess_style = f'width:{scol}px;margin-left:{g1}px;font-size:{se}px;text-align:right'
        if guides:
            sess_style += f';box-shadow:inset -1px 0 0 {t["guide"]}'
        line1 = (f'<div class="line1"><span class="sym" style="font-size:{ss}px;color:{t["text"]}">{sym}</span>'
                 f'<span class="sess tnum" style="{sess_style}">{sess}</span></div>')
        left = f'<div class="left">{line1}'
        if header:
            left += f'<div class="comp" style="color:{t["sec"]}">{comp}</div>'
        left += '</div>'
        right = (f'<div class="right" style="width:{col}px;margin-left:{g3}px"><div class="tnum" style="font-size:{pr}px;line-height:{plh}px;font-weight:600;color:{t["text"]}">{reg}</div>'
                 f'<div class="cap tnum" style="margin-top:{1.5 if header else 1}px;width:{capw}px;height:{caph}px;font-size:{cf}px;padding:0 {3 if capw < 44 else 5}px;background:{t["capgreen"] if up else t["capred"]};color:#FFFFFF">{fmt_pct(regp).replace("−","-")}</div></div>')
        sp = f'<div style="width:{sw}px;margin-left:{g2}px;flex-shrink:0">{spark(sw, sh, up, hash(sym) % 997 + i, t, f"{gid_base}{i}")}</div>'
        inner_rows.append(f'<div class="row" style="height:{row_h}px">{left}{sp}{right}</div>')
    body.append(f'<div style="height:{n_rows*row_h + (n_rows-1)*0.5}px;overflow:hidden;flex-shrink:0">' +
                f'<div style="height:0.5px;background:{t["div"]};flex-shrink:0"></div>'.join(inner_rows) + '</div>')
    body.append(foot)
    return (f'<div class="widget" style="width:{w}px;height:{h}px;border-radius:28px;background:{t["card"]};box-shadow:{t["shadow"]};'
            f'padding:{top_pad}px {inset}px {top_pad}px {inset}px;">' + ''.join(body) +
            f'<div style="position:absolute;right:4px;top:{55.5 if header else 28}px;width:2.5px;height:{44 if header else 24}px;border-radius:1.25px;background:{t["pill"]}"></div></div>')

def foot_small(t, short):
    lab, close = ('Night', 'Fri Dec 4') if short else ('Overnight', 'Close · Fri Dec 4')
    return (f'<div class="foot tnum" style="border-top:0.5px solid {t["div"]};font-size:8.5px;color:{t["sec"]}"><span style="color:{t["night"]};font-weight:600;display:inline-flex;gap:2.5px;align-items:center">'
            f'<svg width="7.5" height="7.5" viewBox="0 0 16 16" fill="{t["night"]}" style="display:block">{MOON}</svg>{lab}</span><span>{close}</span></div>')

def foot_medium(t, compact):
    txt = 'Dec 7 trading day · Fri Dec 4' if compact else 'Mon Dec 7 trading day · Close · Fri Dec 4'
    return (f'<div class="foot tnum" style="border-top:0.5px solid {t["div"]};font-size:9px;color:{t["sec"]}"><span style="display:inline-flex;gap:2.5px;align-items:center">'
            f'<svg width="7.5" height="7.5" viewBox="0 0 16 16" fill="{t["night"]}" style="display:block">{MOON}</svg>{txt}</span><span>Sun 10:48 PM ↻</span></div>')

def foot_large(t):
    return (f'<div class="foot tnum" style="border-top:0.5px solid {t["div"]};font-size:9px;color:{t["sec"]}"><span>Close · Fri Dec 4</span>'
            f'<span style="color:{t["night"]};font-weight:600;display:inline-flex;gap:2.5px;align-items:center"><svg width="7.5" height="7.5" viewBox="0 0 16 16" fill="{t["night"]}" style="display:block">{MOON}</svg>Mon Dec 7 trading day</span></div>')

CSS = """*{box-sizing:border-box;margin:0;padding:0}
html,body{width:%dpx;height:%dpx;overflow:hidden;background:%s;font-family:"Roboto",-apple-system,"Segoe UI",Arial,sans-serif;-webkit-font-smoothing:antialiased}
.tnum{font-variant-numeric:tabular-nums}
.title{height:34px;padding:12px 28px 0;font-size:11.5px;font-weight:600;color:%s;white-space:nowrap}
.stage{display:flex;gap:28px;padding:10px 28px 0;align-items:flex-start}
figure{display:flex;flex-direction:column;align-items:center;gap:8px}
figcaption{font-size:10.5px;color:%s;white-space:nowrap;text-align:center;line-height:14px}
.widget{position:relative;display:flex;flex-direction:column;overflow:hidden}
.hdr{display:flex;align-items:center;flex-shrink:0}
.pill{display:inline-flex;align-items:center;gap:3px;height:16px;padding:0 6px;border-radius:8px;font-size:9.5px;font-weight:600}
.row{display:flex;align-items:center;flex-shrink:0}
.left{flex:1;min-width:0;display:flex;flex-direction:column;justify-content:center}
.line1{display:flex;align-items:baseline;white-space:nowrap}
.sym{flex:1;min-width:0;font-weight:700;letter-spacing:-0.014em;overflow:hidden;text-overflow:ellipsis}
.sess{flex-shrink:0;font-weight:500;white-space:nowrap}
.comp{font-size:10.5px;line-height:12.5px;margin-top:1px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.right{flex-shrink:0;display:flex;flex-direction:column;align-items:flex-end;justify-content:center}
.cap{border-radius:4.5px;display:flex;align-items:center;justify-content:flex-end;font-weight:600}
.foot{height:16.5px;padding-top:2px;display:flex;align-items:center;justify-content:space-between;gap:6px;font-weight:500;white-space:nowrap;flex-shrink:0;margin-top:auto}
"""

def page(name, title, figs, W, H, theme):
    t = THEMES[theme]
    html = (f'<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"/><title>market_viewer — {title}</title><style>'
            + CSS % (W, H, t['stage'], t['title'], t['title']) + '</style></head><body>'
            f'<div class="title">{title}</div><div class="stage">'
            + ''.join(f'<figure>{w}<figcaption>{c}</figcaption></figure>' for w, c in figs) + '</div></body></html>')
    with open(os.path.join(OUT, name + '.html'), 'w') as f:
        f.write(html)

for theme in ('dark', 'light'):
    t = THEMES[theme]
    # 2x2 reference 168x162 (L4) + Fold inner landscape 196x156 (L2)
    figs = [
        (widget(t, 168, 162, 'S', 4, ROWS, 32.0, 4, foot_small(t, False), False, 8, 13, 'a'),
         'Pixel ref · 168×162 dp · <b>L4</b><br/>sym 12 · sess 9.5 · spark 28×16 · price 12'),
        (widget(t, 168, 200, 'S', 4, ROWS, 33.0, 5, foot_small(t, False), False, 8, 13, 'b'),
         'Fold inner portrait · 168×200 dp · <b>L4</b><br/>same type as ref'),
        (widget(t, 196, 156, 'S', 2, ROWS, 40.0, 3, foot_small(t, False), False, 9.25, 13, 'c'),
         'Fold inner landscape · 196×156 dp · <b>L2</b><br/>sym 14 · sess 10.5 · spark 28×16'),
    ]
    page(f'widget-2x2-sparkline-sessioncol-overnight-{theme}',
         f'v0.1.9 round 8b · 2×2 · sparkline always · right-aligned session column · Overnight · {theme}', figs, 700, 300, theme)
    # 2x4 336x162 (L0) + cover 268x140 (L1)
    figs = [
        (widget(t, 336, 162, 'M', 0, ROWS, 32.0, 4, foot_medium(t, False), False, 8, 13, 'd'),
         'Pixel ref · 336×162 dp · <b>L0</b> · session col 88 dp, end-aligned'),
        (widget(t, 268, 140, 'M', 1, ROWS, 35.5, 3, foot_medium(t, True), False, 8, 12, 'e'),
         'Fold cover 5×6 · 268×140 dp · <b>L1</b> · session col 48 dp'),
    ]
    page(f'widget-2x4-sessioncol-overnight-{theme}',
         f'v0.1.9 round 8b · 2×4 · right-aligned session column · Overnight · {theme}', figs, 712, 266, theme)

t = THEMES['dark']
figs = [
    (widget(t, 132, 140, 'S', 6, ROWS, 35.5, 3, foot_small(t, True), False, 8, 12, 'f'),
     'Fold cover 5×6 · 132×140 dp · <b>L6</b><br/>sym 10.5 · whole-$ sess 9.5 · spark 20×14'),
    (widget(t, 152, 180, 'S', 5, ROWS, 36.5, 4, foot_small(t, True), False, 8, 12, 'g'),
     'Fold cover 4×5 · 152×180 dp · <b>L5</b><br/>sym 11 · sess 9 · spark 24×15'),
]
page('widget-2x2-cover-sparkline-overnight-dark',
     'v0.1.9 round 8b · 2×2 Fold cover · same line, sparkline kept · Overnight · dark', figs, 440, 282, 'dark')
figs = [
    (widget(t, 336, 346, 'L', 0, ROWS, 37.0, 7, foot_large(t), False, 8, 13, 'h', header=True),
     'Pixel ref · 336×346 dp · <b>L0 · company line 2</b>'),
    (widget(t, 268, 292, 'L', 1, ROWS, 38.5, 6, foot_large(t), False, 7, 12, 'i', header=True),
     'Fold cover 5×6 · 268×292 dp · <b>L1 · company line 2</b>'),
]
page('widget-4x4-sessioncol-overnight-dark',
     'v0.1.9 round 8b · 4×4 · right-aligned session column · company on line 2 · Overnight · dark', figs, 712, 442, 'dark')
