"""Genera los gráficos de Android y de Google Play a partir del ícono iOS.

Uso (desde la carpeta Android):
    python3 store/tools/graphics.py icons   <ruta al icon.png de 1024 px>
    python3 store/tools/graphics.py feature <ruta al icon.png de 1024 px>
    python3 store/tools/graphics.py notes

Leé el nombre de la app desde app/src/main/res/values/strings.xml.
Volvé a correr "feature" si cambia el nombre.
"""
import os
import re
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
RES = os.path.join(ROOT, "app", "src", "main", "res")
DEBUG_RES = os.path.join(ROOT, "app", "src", "debug", "res")
GRAPHICS = os.path.join(ROOT, "store", "graphics")

BLUE = (0x1A, 0x73, 0xFE)
TEAL = (0x05, 0xC6, 0xCB)
AVENIR = "/System/Library/Fonts/Avenir Next.ttc"
HAND = "/System/Library/Fonts/Noteworthy.ttc"

TAGLINES = {
    "en": "Snap the Wi-Fi note. Get connected.",
    "es": "Fotografía la nota del Wi-Fi y conéctate.",
    "pt-BR": "Fotografe o papel do Wi-Fi e conecte-se.",
    "fr": "Photographiez le papier du Wi-Fi et connectez-vous.",
    "de": "WLAN-Zettel fotografieren und verbunden sein.",
    "it": "Fotografa il foglio del Wi-Fi e connettiti.",
}

# Notas de ejemplo para las capturas de la build de debug.
NOTES = {
    "": ["Welcome!", "Wi-Fi: Rosewood_Guest", "Password: maple-leaf42"],
    "es": ["WiFi: CasaPerez", "Clave: mate2024!"],
    "pt-rBR": ["Rede: CasaDaPraia", "Senha: sol&mar2024"],
    "fr": ["Réseau: Chez_Martin", "Mot de passe: croissant75"],
    "de": ["WLAN: Familie_Huber", "Passwort: Brezel2024"],
    "it": ["Rete: Casa_Rossi", "Password: pizza4stagioni"],
}


def app_name():
    xml = open(os.path.join(RES, "values", "strings.xml"), encoding="utf-8").read()
    return re.search(r'name="app_name"[^>]*>([^<]+)<', xml).group(1)


def gradient(size):
    """Degradé diagonal, como el ícono iOS."""
    w, h = size
    small = Image.new("RGB", (64, 64))
    px = small.load()
    for y in range(64):
        for x in range(64):
            t = min(1.0, max(0.0, (x * 0.4 + y * 0.9) / (63 * 1.3)))
            px[x, y] = tuple(round(a + (b - a) * t) for a, b in zip(BLUE, TEAL))
    return small.resize((w, h), Image.BICUBIC)


def glyph(icon_path):
    """Recorta el dibujo blanco del ícono como máscara alfa."""
    icon = Image.open(icon_path).convert("RGB")
    red = icon.getchannel("R")
    alpha = red.point(lambda r: max(0, min(255, round((r - 26) * 255 / (244 - 26)))))
    white = Image.new("RGBA", icon.size, (255, 255, 255, 0))
    white.putalpha(alpha)
    return white


def icons(icon_path):
    art = glyph(icon_path)
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        canvas = round(108 * scale)
        side = round(64 * scale)
        layer = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
        mark = art.resize((side, side), Image.LANCZOS)
        layer.paste(mark, ((canvas - side) // 2, (canvas - side) // 2), mark)
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        layer.save(os.path.join(folder, "ic_launcher_foreground.png"), optimize=True)
    os.makedirs(GRAPHICS, exist_ok=True)
    play = Image.open(icon_path).convert("RGBA").resize((512, 512), Image.LANCZOS)
    play.save(os.path.join(GRAPHICS, "icon-512.png"), optimize=True)


def wrap(draw, text, font, width):
    lines, line = [], ""
    for word in text.split():
        test = f"{line} {word}".strip()
        if draw.textlength(test, font=font) <= width:
            line = test
        else:
            lines.append(line)
            line = word
    lines.append(line)
    return lines


def feature(icon_path):
    name = app_name()
    art = glyph(icon_path)
    for lang, tagline in TAGLINES.items():
        image = gradient((1024, 500)).convert("RGBA")
        mark = art.resize((340, 340), Image.LANCZOS)
        image.alpha_composite(mark, (70, 80))
        draw = ImageDraw.Draw(image)
        title = ImageFont.truetype(AVENIR, 124, index=_face(AVENIR, "Bold"))
        body = ImageFont.truetype(AVENIR, 40, index=_face(AVENIR, "Medium"))
        x = 470
        draw.text((x, 110), name, font=title, fill="white")
        y = 270
        for line in wrap(draw, tagline, body, 1024 - x - 50):
            draw.text((x, y), line, font=body, fill=(255, 255, 255, 235))
            y += 54
        image.convert("RGB").save(os.path.join(GRAPHICS, f"feature-graphic-{lang}.png"), optimize=True)


def _face(path, style):
    for index in range(32):
        try:
            font = ImageFont.truetype(path, 20, index=index)
        except OSError:
            break
        if font.getname()[1] == style:
            return index
    return 0


def notes():
    """Dibuja una nota escrita a mano sobre una mesa. Solo para debug y para el emulador.

    La nota queda en la mitad de arriba. Así las tarjetas de la app no la tapan en las capturas.
    """
    hand = ImageFont.truetype(HAND, 74, index=_face(HAND, "Bold"))
    for qualifier, lines in NOTES.items():
        w, h = 1440, 1920
        table = Image.new("RGB", (w, h), (92, 70, 52))
        grain = Image.effect_noise((w, h), 18).convert("L")
        table = Image.composite(Image.new("RGB", (w, h), (120, 92, 68)), table, grain)
        table = table.filter(ImageFilter.GaussianBlur(1.2))
        paper = Image.new("RGBA", (960, 620), (250, 248, 240, 255))
        draw = ImageDraw.Draw(paper)
        for row in range(1, 7):
            draw.line([(30, row * 92), (930, row * 92)], fill=(190, 210, 235, 255), width=3)
        width = max(draw.textlength(line, font=hand) for line in lines)
        size = hand.size if width <= 860 else int(hand.size * 860 / width)
        font = ImageFont.truetype(HAND, size, index=_face(HAND, "Bold"))
        first = 2 if len(lines) == 3 else 3
        for index, line in enumerate(lines):
            baseline = (first + index * (1 if len(lines) == 3 else 2) - 1) * 92 + 80
            draw.text((60, baseline), line, font=font, fill=(28, 40, 110, 255), anchor="ls")
        paper = paper.rotate(-3, resample=Image.BICUBIC, expand=True)
        shadow = Image.new("RGBA", paper.size, (0, 0, 0, 0))
        shadow.putalpha(paper.getchannel("A").point(lambda a: 110 if a else 0))
        shadow = shadow.filter(ImageFilter.GaussianBlur(24))
        table = table.convert("RGBA")
        px, py = (w - paper.width) // 2, 640 - paper.height // 2
        table.alpha_composite(shadow, (px + 18, py + 30))
        table.alpha_composite(paper, (px, py))
        folder = os.path.join(DEBUG_RES, "drawable-nodpi" if not qualifier else f"drawable-{qualifier}-nodpi")
        os.makedirs(folder, exist_ok=True)
        table.convert("RGB").save(os.path.join(folder, "demo_note.jpg"), quality=88)


if __name__ == "__main__":
    command = sys.argv[1]
    if command == "icons":
        icons(sys.argv[2])
    elif command == "feature":
        feature(sys.argv[2])
    elif command == "notes":
        notes()
    print("ok")
