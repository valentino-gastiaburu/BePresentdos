"""Genera el ícono 512x512 y el gráfico destacado 1024x500 de Enfoca (diseño propio).
Uso: python store/make_assets.py   (requiere Pillow)"""
from PIL import Image, ImageDraw, ImageFont
import os
OUT = os.path.join(os.path.dirname(__file__), "assets")
SS = 3  # supersampling

def gradient(w, h, c1, c2):
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = (x / w * 0.5 + y / h * 0.5)
            px[x, y] = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
    return img

def rings(d, cx, cy, r, scale=1):
    # Tres anillos concéntricos y un punto: símbolo de "enfoque".
    for rad, wd, a in ((r, 0.045, 140), (r * 0.65, 0.055, 190)):
        w = int(r * wd * 2)
        d.ellipse([cx - rad, cy - rad, cx + rad, cy + rad], outline=(255, 255, 255, a), width=max(w, 2))
    dot = r * 0.30
    d.ellipse([cx - dot, cy - dot, cx + dot, cy + dot], fill=(255, 255, 255, 255))

def icon():
    s = 512 * SS
    base = gradient(s, s, (37, 99, 235), (99, 66, 220)).convert("RGBA")
    ov = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    rings(ImageDraw.Draw(ov), s / 2, s / 2, s * 0.30)
    base.alpha_composite(ov)
    base.resize((512, 512), Image.LANCZOS).convert("RGBA").save(os.path.join(OUT, "icon-512.png"))

def font(name, size):
    for p in (f"C:/Windows/Fonts/{name}", f"/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def feature():
    w, h = 1024 * SS, 500 * SS
    base = gradient(w, h, (30, 64, 175), (99, 66, 220)).convert("RGBA")
    ov = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    rings(d, w * 0.80, h * 0.50, h * 0.36)
    base.alpha_composite(ov)
    d = ImageDraw.Draw(base)
    d.text((70 * SS, 150 * SS), "Enfoca", font=font("segoeuib.ttf", 96 * SS), fill="white")
    d.text((74 * SS, 275 * SS), "Una pausa antes de abrir.", font=font("segoeui.ttf", 40 * SS), fill=(255, 255, 255, 230))
    d.text((74 * SS, 330 * SS), "Límites y bloqueos que tú eliges.", font=font("segoeui.ttf", 40 * SS), fill=(255, 255, 255, 230))
    base.resize((1024, 500), Image.LANCZOS).convert("RGB").save(os.path.join(OUT, "feature-graphic-1024x500.png"))

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    icon(); feature(); print("ok")
