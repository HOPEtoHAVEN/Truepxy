from PIL import Image, ImageDraw, ImageFont
import os

BASE = "app/src/main/res"
ACCENT = (139, 186, 255, 255)   # #8bbaff
PANEL = (16, 20, 26, 255)       # #10141a
WHITE = (233, 238, 245, 255)    # #e9eef5

def rounded_square(size, color, radius_ratio=0.22):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * radius_ratio), fill=color)
    return img

def glyph_T(canvas_size, color, scale=0.52):
    img = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    g = int(canvas_size * scale)
    x0 = (canvas_size - g) // 2
    y0 = (canvas_size - g) // 2
    bar_h = int(g * 0.20)
    stem_w = int(g * 0.22)
    # top bar
    d.rounded_rectangle([x0, y0, x0 + g, y0 + bar_h], radius=bar_h // 2, fill=color)
    # stem
    sx0 = x0 + (g - stem_w) // 2
    d.rounded_rectangle([sx0, y0, sx0 + stem_w, y0 + g], radius=stem_w // 2, fill=color)
    return img

def legacy_icon(size):
    bg = rounded_square(size, ACCENT)
    t = glyph_T(size, PANEL, scale=0.5)
    bg.alpha_composite(t)
    return bg

def adaptive_foreground(canvas):
    # Keep content within the ~66% safe zone used by adaptive icons.
    img = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    t = glyph_T(canvas, WHITE, scale=0.40)
    img.alpha_composite(t)
    return img

legacy_sizes = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}
fg_sizes = {
    "mipmap-mdpi": 108,
    "mipmap-hdpi": 162,
    "mipmap-xhdpi": 216,
    "mipmap-xxhdpi": 324,
    "mipmap-xxxhdpi": 432,
}

for folder, size in legacy_sizes.items():
    d = os.path.join(BASE, folder)
    os.makedirs(d, exist_ok=True)
    legacy_icon(size).save(os.path.join(d, "ic_launcher.png"))
    legacy_icon(size).save(os.path.join(d, "ic_launcher_round.png"))

for folder, size in fg_sizes.items():
    d = os.path.join(BASE, folder)
    os.makedirs(d, exist_ok=True)
    adaptive_foreground(size).save(os.path.join(d, "ic_launcher_foreground.png"))

print("Icons generated.")
