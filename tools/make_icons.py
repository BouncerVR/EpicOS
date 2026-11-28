#!/usr/bin/env python3
"""Builds every launcher icon from the Epic OS artwork.

Drop a square picture at artifacts/epic-icon.png and a full-bleed copy at
artifacts/epic-icon-adaptive.png, then run this script. The legacy and round
PNGs use the tight crop (the character fills the tile); the adaptive layer uses
the full artwork, because the launcher crops the outside of that layer itself.

The artwork is full-bleed: it covers the whole tile and the launcher's mask does
the shaping, which is what a picture (rather than a glyph) wants. Downscaling
uses Lanczos so the small densities stay crisp.
"""
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "app", "src", "main", "res")
ARTIFACTS = os.path.join(HERE, "..", "artifacts")
SOURCE = os.path.join(ARTIFACTS, "epic-icon.png")
SOURCE_ADAPTIVE = os.path.join(ARTIFACTS, "epic-icon-adaptive.png")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

# The picture covers the whole tile; the mask shapes it.
LEGACY_SCALE = 1.0
ROUND_SCALE = 1.0
ADAPTIVE_SCALE = 1.0

NAVY = (14, 17, 48, 255)
GOLD = (241, 217, 122, 255)


def placeholder(size: int = 864) -> Image.Image:
    img = Image.new("RGBA", (size, size), NAVY)
    centre = size / 2.0
    radius = int(size * 0.26)

    moon = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(moon)
    md.ellipse([centre - radius, centre - radius, centre + radius, centre + radius], fill=255)
    shift = int(radius * 0.42)
    md.ellipse([centre - radius + shift, centre - radius - shift,
                centre + radius + shift, centre + radius - shift], fill=0)
    img.paste(Image.new("RGBA", (size, size), GOLD), (0, 0), moon)

    draw = ImageDraw.Draw(img)
    cx, cy, arm = int(size * 0.71), int(size * 0.31), int(size * 0.055)
    draw.polygon([(cx, cy - arm), (cx + arm * 0.26, cy - arm * 0.26), (cx + arm, cy),
                  (cx + arm * 0.26, cy + arm * 0.26), (cx, cy + arm),
                  (cx - arm * 0.26, cy + arm * 0.26), (cx - arm, cy),
                  (cx - arm * 0.26, cy - arm * 0.26)], fill=GOLD)
    return img


def source_art(path: str) -> Image.Image:
    if os.path.exists(path):
        img = Image.open(path).convert("RGBA")
        side = min(img.size)
        left = (img.width - side) // 2
        top = (img.height - side) // 2
        return img.crop((left, top, left + side, top + side))
    return placeholder()


def corner_color(art: Image.Image) -> tuple:
    """The artwork's own edge colour, used to pad the tile so it blends."""
    width, height = art.size
    points = [(2, 2), (width - 3, 2), (2, height - 3), (width - 3, height - 3)]
    total = [0, 0, 0]
    for x, y in points:
        pixel = art.getpixel((x, y))
        for i in range(3):
            total[i] += pixel[i]
    return (total[0] // 4, total[1] // 4, total[2] // 4, 255)


def framed(art: Image.Image, size: int, scale: float,
           round_icon: bool = False, apply_mask: bool = True) -> Image.Image:
    tile = Image.new("RGBA", (size, size), corner_color(art))
    inner = max(1, int(size * scale))
    resample = Image.NEAREST if inner >= art.width else Image.LANCZOS
    tile.paste(art.resize((inner, inner), resample), ((size - inner) // 2, (size - inner) // 2))
    if not apply_mask:
        return tile
    big = size * 4
    mask = Image.new("L", (big, big), 0)
    draw = ImageDraw.Draw(mask)
    if round_icon:
        draw.ellipse([0, 0, big - 1, big - 1], fill=255)
    else:
        draw.rounded_rectangle([0, 0, big - 1, big - 1], radius=int(big * 0.22), fill=255)
    tile.putalpha(mask.resize((size, size), Image.LANCZOS))
    return tile


def main() -> None:
    os.makedirs(ARTIFACTS, exist_ok=True)
    art = source_art(SOURCE)
    art_adaptive = source_art(SOURCE_ADAPTIVE)

    # Adaptive layer: square and padded, because the launcher crops the outside.
    adaptive = os.path.join(ROOT, "drawable-nodpi")
    os.makedirs(adaptive, exist_ok=True)
    framed(art_adaptive, 864, ADAPTIVE_SCALE, apply_mask=False).save(
        os.path.join(adaptive, "ic_launcher_art.png"))

    for density, size in SIZES.items():
        folder = os.path.join(ROOT, "mipmap-" + density)
        os.makedirs(folder, exist_ok=True)
        framed(art, size, LEGACY_SCALE).save(os.path.join(folder, "ic_launcher.png"))
        framed(art, size, ROUND_SCALE, round_icon=True).save(
            os.path.join(folder, "ic_launcher_round.png"))

    # Previews for the repo: the rounded icon and what a circular mask shows.
    framed(art, 512, LEGACY_SCALE).save(os.path.join(ARTIFACTS, "epic-icon-preview.png"))
    framed(art, 512, ADAPTIVE_SCALE, round_icon=True).save(
        os.path.join(ARTIFACTS, "epic-icon-circle-preview.png"))
    print("icons written from", "artwork" if os.path.exists(SOURCE) else "placeholder")


if __name__ == "__main__":
    main()
