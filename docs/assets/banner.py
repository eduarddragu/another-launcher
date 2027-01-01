"""Regenerates the README banner and badges (light and dark).

Palette and type follow the app: Outfit where its siblings have Cormorant Garamond. The banner shows Home's
clock the way the app draws it (ClockTile in ui/Home.kt). GitHub can't load web fonts, so each SVG carries the fonts it
uses, cut to plain ASCII and fetched from Google Fonts while it's written. Run: python3 docs/assets/banner.py
"""
import base64
import math
import re
import string
import urllib.parse
import urllib.request
from pathlib import Path

OUT = Path(__file__).resolve().parent
# Each embedded face has its own family name, so a weight never falls back onto another.
FACES = {
    "title": ("Outfit", "wght@400"),
    "sans": ("DM Sans", "wght@400"),
    "mono": ("Geist Mono", "wght@500"),
}
TITLE = "'e-title', 'Outfit', 'DM Sans', -apple-system, 'Segoe UI', Helvetica, Arial, sans-serif"
SANS = "'e-sans', 'DM Sans', -apple-system, 'Segoe UI', Helvetica, Arial, sans-serif"
MONO = "'e-mono', 'Geist Mono', ui-monospace, SFMono-Regular, Menlo, Consolas, monospace"

_faces = {}


def font_style(*keys):
    """A <style> with the given faces as data URLs (woff2, ASCII only)."""
    rules = []
    for key in keys:
        if key not in _faces:
            family, axes = FACES[key]
            text = urllib.parse.quote("".join(ch for ch in string.printable if ch.isprintable()))
            url = f"https://fonts.googleapis.com/css2?family={family.replace(' ', '+')}:{axes}&text={text}"
            # A modern User-Agent, or Google serves TTF instead of woff2.
            ua = {"User-Agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Safari/537.36"}
            css = urllib.request.urlopen(urllib.request.Request(url, headers=ua)).read().decode()
            src = re.search(r"url\((https:[^)]+)\)", css).group(1)
            data = base64.b64encode(urllib.request.urlopen(urllib.request.Request(src, headers=ua)).read()).decode()
            _faces[key] = f"@font-face{{font-family:'e-{key}';src:url(data:font/woff2;base64,{data}) format('woff2');}}"
        rules.append(_faces[key])
    return "<style>" + "".join(rules) + "</style>"


def badges(name, t, items, file):
    """A row of badges in the app's labels: the key on the accent, the value on the card colour."""
    # Small enough for the whole row, "by" included, to fit the README column on one line.
    h, pad, char, gap, size = 22, 7, 7.0, 6, 10
    x, parts = 0, []
    for key, value in items:
        kw = len(key) * char + 2 * pad
        vw = len(value) * char + 2 * pad if value else 0
        w = kw + vw
        parts.append(f'<rect x="{x + 0.5}" y="0.5" width="{w - 1}" height="{h - 1}" rx="6" fill="{t["cell"]}" stroke="{t["border"]}"/>')
        parts.append(f'<path d="M{x + 6},0.5 H{x + kw} V{h - 0.5} H{x + 6} A5.5,5.5 0 0 1 {x + 0.5},{h - 6} V6 A5.5,5.5 0 0 1 {x + 6},0.5 Z" fill="{t["accent"]}"/>' if vw else f'<rect x="{x + 0.5}" y="0.5" width="{w - 1}" height="{h - 1}" rx="6" fill="{t["accent"]}"/>')
        parts.append(f'<text x="{x + pad}" y="15" font-family="{MONO}" font-size="{size}" letter-spacing="1" fill="{t["bg"]}">{key}</text>')
        if vw:
            parts.append(f'<text x="{x + kw + pad}" y="15" font-family="{MONO}" font-size="{size}" letter-spacing="1" fill="{t["fg"]}">{value}</text>')
        x += w + gap
    width = x - gap
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" width="{width:.0f}" height="{h}" viewBox="0 0 {width:.0f} {h}" role="img" aria-label="{", ".join(" ".join(filter(None, i)) for i in items)}">{font_style("mono")}{"".join(parts)}</svg>\n'
    (OUT / f"{file}-{name}.svg").write_text(svg)

THEMES = {
    "light": dict(bg="#faf8f5", border="#e2dbd2", line="#c9bfb4", fg="#1a1714", muted="#5a4e42", cell="#ece5db", accent="#b04619"),
    "dark": dict(bg="#1a1714", border="#342c26", line="#4a3f36", fg="#e6ded3", muted="#b3a597", cell="#2a2420", accent="#e8743f"),
}

W, H = 1280, 360
PLANET = "#f2c84b"


def clock(t, cx, cy, r, hour, minute):
    """The time inside a twelve-hour orbit, with the habit tracker's planet as its hand."""
    def at(degrees):
        a = math.radians(degrees)
        return cx + math.sin(a) * r, cy - math.cos(a) * r

    parts = [f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="none" stroke="{t["line"]}" stroke-width="2.5"/>']
    for i in range(12):
        x, y = at(i * 30)
        parts.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="{5 if i % 3 == 0 else 3}" fill="{t["muted"]}"/>')
    x, y = at((hour % 12 * 60 + minute) / 720 * 360)
    parts.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="18" fill="{PLANET}"/>')
    parts.append(f'<ellipse cx="{x:.1f}" cy="{y:.1f}" rx="28" ry="8" fill="none" stroke="{t["fg"]}" stroke-opacity="0.75" stroke-width="3" transform="rotate(-24 {x:.1f} {y:.1f})"/>')
    parts.append(f'<text x="{cx}" y="{cy + 12}" text-anchor="middle" font-family="{TITLE}" font-size="66" letter-spacing="-1" fill="{t["fg"]}">{hour}:{minute:02}</text>')
    # The spacing after the last letter counts in the width: half of it back, or the line sits left.
    parts.append(f'<text x="{cx + 1.5}" y="{cy + 44}" text-anchor="middle" font-family="{MONO}" font-size="15" letter-spacing="3" fill="{t["accent"]}">ALARM 07:30</text>')
    return "\n  ".join(parts)


def banner(name, t):
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}" role="img" aria-label="(Another) Launcher">
  {font_style("title", "sans", "mono")}
  <rect x="1" y="1" width="{W - 2}" height="{H - 2}" rx="18" fill="{t["bg"]}" stroke="{t["border"]}" stroke-width="2"/>
  <text x="72" y="92" font-family="{MONO}" font-size="15" letter-spacing="4" fill="{t["accent"]}">A HOME SCREEN FOR ONE</text>
  <text x="70" y="148" font-family="{TITLE}" font-size="44" letter-spacing="-0.5" fill="{t["accent"]}">(Another)</text>
  <text x="66" y="230" font-family="{TITLE}" font-size="88" letter-spacing="-2" fill="{t["fg"]}">Launcher</text>
  <text x="72" y="278" font-family="{SANS}" font-size="22" fill="{t["muted"]}">Where the other three meet.</text>
  <text x="72" y="308" font-family="{SANS}" font-size="22" fill="{t["muted"]}">Instagram takes the long way round.</text>
  {clock(t, 1030, 180, 128, 17, 30)}
</svg>
'''
    (OUT / f"banner-{name}.svg").write_text(svg)


BADGES = [("KOTLIN", "2.4"), ("UI", "JETPACK COMPOSE"), ("ANDROID", "14+"), ("INTERNET", "NOT EVEN ASKED"), ("LICENSE", "GPL V3")]

for name, t in THEMES.items():
    banner(name, t)
    badges(name, t, BADGES, "badges")
    badges(name, t, [("BY", "EDUARDDRAGU.DEV")], "badge-by")
print("written:", ", ".join(sorted(p.name for p in OUT.glob("*.svg"))))
