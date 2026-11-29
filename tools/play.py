"""Builds the Google Play graphics in docs/google-play/graphics, as village post: parchment, postage stamps with the
pets, postmarks and wax seals, the screens laid on the sheet like prints.

    python tools/play.py               # from docs/raw
    python tools/play.py --from-build  # first copies the screens just drawn by RenderStore into docs/raw

Takes docs/raw/<lang>/<n>-<name>.webp (the store screens, drawn without a phone by RenderStore, see the README in
docs/google-play) and writes the 512 px icon, the 1024x500 feature graphics and eight 1080x1920 captioned screenshots
per language. Play wants screenshots no longer than twice their width, so each screen runs off the bottom edge under
its caption. The icon is docs/logo.png on a full square.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs/google-play/graphics"
RAW = ROOT / "docs/raw"
RES = ROOT / "app/src/main/res"
ART = RES / "drawable-nodpi"
PETS = ROOT / "promo/pets"
INK, SOFT, RED, BLUE = (46, 36, 24), (112, 94, 70), (160, 44, 36), (38, 64, 120)
PRINT = (252, 247, 234)

font = lambda name, size: ImageFont.truetype(str(RES / "font" / name), size)
SERIF_B = lambda s: font("pt_serif_bold.ttf", s)
HAND = lambda s: font("caveat.ttf", s)

# app: house look, stamp colour (as in the village and the Threads posts)
APPS = {
    "puffling": ("tea", 0x3E8FB0), "pumpling": ("gym", 0xC9783A), "pennyling": ("burrow", 0x5E8A4E), "reelkin": ("cinema", 0x9E3B4A),
    "inkling": ("tower", 0x7A5BB5), "questling": ("tavern", 0xB5523E), "songling": ("studio", 0xC8553D), "keyling": ("desk", 0x3557C9),
    "familiar": ("reading", 0xAE93FF), "wildling": ("lodge", 0x8A5A34), "roamling": ("gate", 0x5F7C8A), "knackling": ("workshop", 0xB4473A),
    "deskling": ("office", 0x2F6B4F),
}

# The order in the store, the caption (a line in serif, a handwritten one) in each language, and what lies on the sheet:
# ("stamp", app) a postage stamp with its pet, ("seal",) wax, ("mark",) a postmark, ("jar",) the firefly jar.
PAGES = [
    ("1-village", ("One valley for the pets", "of all your apps"), "every app builds its own house",
     ("Одна долина для питомцев", "всех приложений"), "каждое приложение – свой дом", ("seal",)),
    ("2-house", ("Drop in on any house",), "and see how its week went",
     ("Загляните в гости",), "как прошла неделя в каждом доме", ("stamp", "questling")),
    ("3-shop", ("Everything you do", "brings fireflies"), "spend them on wells, lamps and a windmill",
     ("Каждое дело приносит", "светлячков"), "а на них – колодцы, фонари и мельница", ("jar",)),
    ("4-winter", ("Winter, autumn or spring",), "paths, weather and new looks for houses",
     ("Зима, осень или весна",), "дорожки, погода и новые облики домов", ("stamp", "puffling")),
    ("5-album", ("A stamp album",), "every resident of the valley is a stamp",
     ("Альбом марок",), "каждый житель долины – марка", ("mark",)),
    ("6-gazette", ("The village gazette",), "and the week hour by hour, house by house",
     ("Деревенский вестник",), "и вся неделя по часам и домам", ("stamp", "familiar")),
    ("7-tasks", ("Weekly tasks and achievements",), "each one brings the village fireflies",
     ("Задания недели и достижения",), "за каждое – светлячки в банку", ("seal",)),
    ("8-arrange", ("Put the houses", "where you like"), "try it out first, then tap Done",
     ("Расставьте дома", "как нравится"), "сначала примерка, потом «Готово»", ("stamp", "pennyling", "whole")),
]


def art(name):
    return Image.open(ART / f"{name}.webp").convert("RGBA")


def pet(name):
    im = Image.open(PETS / f"{name}.png").convert("RGBA")
    return im.crop(im.getbbox())


def fit(im, w, h):
    k = min(w / im.width, h / im.height)
    return im.resize((max(1, round(im.width * k)), max(1, round(im.height * k))), Image.LANCZOS if k < 1 else Image.NEAREST)


def rgb(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255)


def mix(a, b, k):
    return tuple(round(x + (y - x) * k) for x, y in zip(a, b))


def paste(base, im, xy):
    base.alpha_composite(im, (round(xy[0]), round(xy[1])))


def shadowed(base, im, xy, blur=12, off=(0, 10), alpha=90):
    sh = Image.new("RGBA", (im.width + 4 * blur, im.height + 4 * blur), (0, 0, 0, 0))
    sh.paste((40, 26, 12, 255), (2 * blur, 2 * blur), im.split()[3].point(lambda v: v * alpha // 255))
    paste(base, sh.filter(ImageFilter.GaussianBlur(blur)), (xy[0] - 2 * blur + off[0], xy[1] - 2 * blur + off[1]))
    paste(base, im, xy)


def rot(im, deg):
    return im.rotate(deg, resample=Image.BICUBIC, expand=True) if deg else im


def parchment(W, H):
    side = max(W, H)
    bg = Image.open(ART / "paper_tex.webp").convert("RGB").resize((side, side), Image.LANCZOS).crop((0, 0, W, H)).convert("RGBA")
    # a warm vignette, darker at the edges like an old sheet
    v = Image.new("L", (W, H), 0)
    ImageDraw.Draw(v).ellipse((-W // 5, -H // 8, W + W // 5, H + H // 8), fill=255)
    v = v.filter(ImageFilter.GaussianBlur(min(W, H) // 7))
    edge = Image.new("RGBA", (W, H), (150, 110, 60, 0))
    edge.putalpha(v.point(lambda x: (255 - x) * 70 // 255))
    bg.alpha_composite(edge)
    return bg


FRAME = art("frame_stamp")  # 305x320, the hole about 40..265 x 37..282


def stamp(app, w):
    """A postage stamp: the app's colour in engraved lines, its house behind and its pet in front, in the perforated frame."""
    k = w / FRAME.width
    h = round(FRAME.height * k)
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    x0, y0, x1, y1 = round(40 * k), round(37 * k), round(265 * k), round(282 * k)
    look, col = APPS[app]
    col = rgb(col)
    paper = (250, 244, 228)
    field = Image.new("RGBA", (x1 - x0, y1 - y0), mix(col, paper, 0.72) + (255,))
    fd = ImageDraw.Draw(field)
    for i in range(0, field.height, max(4, round(9 * k))):
        fd.line((0, i, field.width, i), fill=mix(col, paper, 0.62) + (255,), width=1)
    fw, fh = field.size
    hs = fit(art(f"house_{look}_0"), fw * 0.62, fh * 0.44)
    hs.putalpha(hs.split()[3].point(lambda v: v * 200 // 255))
    paste(field, hs, (fw * 0.03, fh * 0.04))
    p = fit(pet(app), fw * 0.76, fh * 0.72)
    paste(field, p, (fw - p.width - fw * 0.03, fh - p.height - fh * 0.02))
    out.paste(field, (x0, y0))
    out.alpha_composite(FRAME.resize((w, h), Image.LANCZOS))
    return out


def postmark(img, xy, w, deg=-12, alpha=0.85):
    pm = art("postmark")
    pm = pm.resize((w, round(pm.height * w / pm.width)), Image.LANCZOS)
    pm.putalpha(pm.split()[3].point(lambda v: int(v * alpha)))
    paste(img, rot(pm, deg), xy)


def seal(img, xy, w, deg=0):
    s = art("seal")
    s = s.resize((w, round(s.height * w / s.width)), Image.LANCZOS)
    shadowed(img, rot(s, deg), xy, blur=6, off=(0, 5), alpha=80)


def content(im):
    """The screen without the white below a sheet's content: the paper goes on instead."""
    grey = im.convert("L")
    bottom = im.height
    while bottom > im.height // 2 and min(grey.getpixel((x, bottom - 1)) for x in range(0, im.width, 37)) > 250:
        bottom -= 1
    if bottom < im.height:
        paper = im.getpixel((im.width // 2, bottom - 4))
        im = im.copy()
        ImageDraw.Draw(im).rectangle((0, bottom, im.width, im.height), fill=paper)
    return im


def print_(im, w, border=16, r=34):
    """A screen as a print with a cream border."""
    h = round(im.height * w / im.width)
    im = im.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (w + 2 * border, h + 2 * border), (0, 0, 0, 0))
    ImageDraw.Draw(out).rounded_rectangle((0, 0, out.width - 1, out.height - 1), r + border // 2, fill=PRINT + (255,))
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), r, fill=255)
    out.paste(im, (border, border), m)
    return out


def caption(d, lines, sub, W, y):
    size = 76
    while max(d.textlength(t, font=SERIF_B(size)) for t in lines) > W - 120:
        size -= 2
    for t in lines:
        d.text((W / 2, y), t, font=SERIF_B(size), fill=INK, anchor="ma")
        y += round(size * 1.12)
    hs = 58
    while d.textlength(sub, font=HAND(hs)) > W - 120:
        hs -= 2
    d.text((W / 2, y + 6), sub, font=HAND(hs), fill=RED, anchor="ma")
    return y + 6 + hs


def screenshot(src, lines, sub, prop, deg):
    W, H = 1080, 1920
    g = parchment(W, H)
    d = ImageDraw.Draw(g)
    top = caption(d, lines, sub, W, 70) + 44
    im = content(Image.open(src).convert("RGB"))
    # a screen whose point is at its bottom (the bar of moving houses) is shown whole, a little smaller
    w = round((H - top - 60) * im.width / im.height) if "whole" in prop else 860
    pr = rot(print_(im, w), deg)
    shadowed(g, pr, ((W - pr.width) / 2, top), blur=16, off=(4, 14), alpha=110)
    right = (W + pr.width) / 2
    # one thing from the village post lies on the corner of the print
    kind = prop[0]
    if kind == "stamp":
        st = rot(stamp(prop[1], 210), 8)
        x = min(W - st.width - 16, right - st.width * 0.7)
        postmark(g, (x - 120, top - 6), 180, deg=-16, alpha=0.7)
        shadowed(g, st, (x, top - 10), blur=8, off=(3, 8), alpha=90)
    elif kind == "seal":
        seal(g, (min(W - 160, right - 110), top - 14), 140, deg=12)
    elif kind == "mark":
        postmark(g, (right - 260, top - 16), 260, deg=-14, alpha=0.8)
    elif kind == "jar":
        jar = rot(fit(art("icon_jar"), 150, 200), 8)
        shadowed(g, jar, (min(W - jar.width - 14, right - jar.width * 0.7), top - 24), blur=8, off=(2, 8), alpha=90)
    return g.convert("RGB")


def feature(lang):
    W, H = 1024, 500
    g = parchment(W, H)
    d = ImageDraw.Draw(g)
    # the valley, cut from the first screen, as a print on the right
    im = Image.open(RAW / lang / "1-village.webp").convert("RGB")
    k = im.width / 1080
    im = im.crop((0, round(330 * k), im.width, round(1330 * k)))  # below the chat bubble
    pr = rot(print_(im, 400, border=12, r=22), -3)
    shadowed(g, pr, (W - pr.width - 30, (H - pr.height) / 2), blur=12, off=(3, 10), alpha=110)
    logo = Image.open(ROOT / "docs/logo.png").convert("RGBA").resize((112, 112), Image.LANCZOS)
    shadowed(g, logo, (60, 60), blur=6, off=(0, 5), alpha=70)
    d.text((190, 112), "Lingvale", font=SERIF_B(78), fill=INK, anchor="lm")
    lines = ("A village where the pets", "of all our apps live together") if lang == "en" else ("Деревня, где вместе живут", "питомцы всех приложений")
    f = HAND(50)
    while max(d.textlength(t, font=f) for t in lines) > 520:
        f = HAND(f.size - 2)
    for i, t in enumerate(lines):
        d.text((64, 214 + i * (f.size + 4)), t, font=f, fill=RED if i else BLUE)
    for i, (app, deg) in enumerate([("pennyling", -7), ("reelkin", 5), ("pumpling", -3)]):
        st = rot(stamp(app, 130), deg)
        shadowed(g, st, (54 + i * 142, 330 + (8 if deg > 0 else 0)), blur=6, off=(2, 6), alpha=90)
    postmark(g, (300, 312), 150, deg=-12, alpha=0.75)
    save(g, OUT / f"feature-graphic-{lang}.png")


def save(im, path):
    """Store graphics stay lossless: a 256-colour palette repaints the rarer pets (a purple octopus turns brown)."""
    im.convert("RGB").save(path, optimize=True)


def main():
    if "--from-build" in sys.argv:
        for lang in ("en", "ru"):
            (RAW / lang).mkdir(parents=True, exist_ok=True)
            for name, *_ in PAGES:
                # only the source of the prints, which are smaller still: WebP at 92 is a sixth of a PNG and looks the same there
                im = Image.open(ROOT / "app/build/art/store" / lang / (name.split("-", 1)[1] + ".png")).convert("RGB")
                im.save(RAW / lang / f"{name}.webp", quality=92, method=6)
    OUT.mkdir(parents=True, exist_ok=True)
    # Play rounds the icon itself: the logo goes on a full square of its own background, no transparent corners.
    logo = Image.open(ROOT / "docs/logo.png").convert("RGBA").resize((512, 512), Image.LANCZOS)
    square = Image.new("RGBA", (512, 512), logo.getpixel((256, 6))[:3] + (255,))
    square.alpha_composite(logo)
    square.convert("RGB").save(OUT / "icon-512.png", optimize=True)
    for lang in ("en", "ru"):
        feature(lang)
        folder = OUT / f"screenshots-{lang}"
        folder.mkdir(exist_ok=True)
        for i, (name, en, en_sub, ru, ru_sub, prop) in enumerate(PAGES, 1):
            lines, sub = (en, en_sub) if lang == "en" else (ru, ru_sub)
            save(screenshot(RAW / lang / f"{name}.webp", lines, sub, prop, [1.2, -1.2][i % 2]), folder / f"{i}.png")
    print("done:", OUT)


if __name__ == "__main__":
    main()
