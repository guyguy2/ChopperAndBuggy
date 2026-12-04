#!/usr/bin/env python3
"""
Deterministic 16-bit pixel-art synthesizer for Chopper & Buggy sprites when
image-generator quota is exhausted:
- Palette-remaps enemy_copter_gold_1/2 from the generated enemy_copter_green_1/2.
- Draws crisp outlined, multi-shade 16-bit sprites on native pixel grids
  (nearest-neighbor upscaled to exact target widths, zero magenta/pink).
"""

from __future__ import annotations

import math
import os
import numpy as np
from PIL import Image, ImageDraw

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")

OUTLINE = (14, 18, 28, 255)
STEEL_DK = (52, 62, 80, 255)
STEEL_MD = (96, 112, 136, 255)
STEEL_LT = (158, 174, 198, 255)
STEEL_HI = (212, 224, 240, 255)
OLIVE_DK = (54, 68, 42, 255)
OLIVE_MD = (86, 108, 64, 255)
OLIVE_LT = (128, 152, 92, 255)
AMBER_DK = (168, 86, 12, 255)
AMBER_MD = (238, 148, 24, 255)
AMBER_LT = (254, 212, 82, 255)
RED_DK = (138, 24, 34, 255)
RED_MD = (216, 46, 58, 255)
RED_LT = (252, 118, 92, 255)
CYAN_DK = (14, 108, 142, 255)
CYAN_MD = (34, 211, 238, 255)
CYAN_LT = (182, 248, 255, 255)
DARK_WHEEL = (28, 32, 42, 255)


def new_grid(w: int, h: int) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def add_pixel_outline(img: Image.Image) -> Image.Image:
    """Adds a crisp 1px dark pixel-art outline around opaque regions."""
    arr = np.array(img, dtype=np.uint8)
    h, w, _ = arr.shape
    padded = np.zeros((h + 2, w + 2, 4), dtype=np.uint8)
    padded[1 : h + 1, 1 : w + 1] = arr
    alpha = padded[:, :, 3] > 0
    nbr = (
        np.roll(alpha, 1, axis=0)
        | np.roll(alpha, -1, axis=0)
        | np.roll(alpha, 1, axis=1)
        | np.roll(alpha, -1, axis=1)
    )
    outline_mask = nbr & (~alpha)
    padded[outline_mask] = OUTLINE
    out = Image.fromarray(padded, mode="RGBA")
    bbox = out.getbbox()
    return out.crop(bbox) if bbox else out


def save_pixel_sprite(name: str, grid_img: Image.Image, target_w: int, add_outline: bool = True) -> None:
    if add_outline:
        grid_img = add_pixel_outline(grid_img)
    nw = target_w
    nh = max(1, int(round(grid_img.height * (nw / float(grid_img.width)))))
    scaled = grid_img.resize((nw, nh), Image.Resampling.NEAREST)
    scaled.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)


def make_gold_copters() -> None:
    for idx in (1, 2):
        src_path = os.path.join(OUT_DIR, f"enemy_copter_green_{idx}.png")
        if not os.path.exists(src_path):
            continue
        arr = np.array(Image.open(src_path).convert("RGBA"), dtype=np.uint8)
        r = arr[:, :, 0].astype(np.float32)
        g = arr[:, :, 1].astype(np.float32)
        b = arr[:, :, 2].astype(np.float32)
        a = arr[:, :, 3] > 20

        # Shift jungle-green hull pixels into gleaming bright metallic gold
        is_green = a & (g >= r * 0.88) & (g > b + 4) & ((r + g + b) > 45)
        lum = np.clip((0.35 * r + 0.55 * g + 0.10 * b) / 115.0, 0.45, 1.0)
        arr[is_green, 0] = np.clip(255.0 * lum[is_green], 0, 255).astype(np.uint8)
        arr[is_green, 1] = np.clip(208.0 * lum[is_green], 0, 255).astype(np.uint8)
        arr[is_green, 2] = np.clip(48.0 * lum[is_green], 0, 255).astype(np.uint8)

        # Shift amber canopy to bright cobalt-cyan
        is_canopy = a & (r > 130) & (g > 70) & (b < 80) & (~is_green)
        arr[is_canopy, 0] = 48
        arr[is_canopy, 1] = 220
        arr[is_canopy, 2] = 248

        Image.fromarray(arr, mode="RGBA").save(os.path.join(OUT_DIR, f"enemy_copter_gold_{idx}.png"), optimize=True)


def synth_clamshell() -> None:
    # Closed bunker dome
    img, d = new_grid(32, 24)
    d.rectangle((2, 18, 29, 22), fill=STEEL_DK)
    d.rectangle((4, 19, 27, 21), fill=AMBER_MD)
    for x in range(5, 27, 4):
        d.rectangle((x, 19, x + 1, 21), fill=STEEL_DK)
    d.pieslice((3, 5, 28, 28), 180, 360, fill=OLIVE_MD)
    d.pieslice((6, 7, 25, 25), 195, 345, fill=OLIVE_LT)
    d.rectangle((14, 7, 17, 17), fill=STEEL_DK)
    d.rectangle((10, 12, 13, 14), fill=RED_MD)
    save_pixel_sprite("enemy_clamshell_closed", img, 64)

    # Open AA dome with dual barrels pointing up-left
    img, d = new_grid(34, 28)
    d.rectangle((4, 21, 30, 25), fill=STEEL_DK)
    d.rectangle((6, 22, 28, 24), fill=AMBER_MD)
    # Split hinged shells
    d.polygon([(4, 20), (4, 11), (11, 13), (12, 20)], fill=OLIVE_MD)
    d.polygon([(29, 20), (29, 9), (22, 12), (21, 20)], fill=OLIVE_MD)
    # Center turret & dual AA barrels angled up-left
    d.rectangle((12, 13, 21, 20), fill=STEEL_MD)
    d.line((15, 14, 4, 4), fill=RED_MD, width=2)
    d.line((18, 16, 7, 6), fill=STEEL_LT, width=2)
    d.point((4, 4), fill=AMBER_LT)
    d.point((7, 6), fill=AMBER_LT)
    save_pixel_sprite("enemy_clamshell_open", img, 68)


def synth_rocket_truck() -> None:
    img, d = new_grid(42, 26)
    # Armored flatbed + cab facing LEFT
    d.rectangle((3, 13, 38, 19), fill=STEEL_MD)
    d.rectangle((3, 9, 13, 18), fill=STEEL_LT)
    d.rectangle((4, 10, 9, 13), fill=CYAN_MD)  # windshield
    d.rectangle((15, 11, 37, 14), fill=OLIVE_MD)
    # Angled SAM launcher rack pointing up-left
    d.polygon([(16, 12), (24, 3), (35, 6), (27, 14)], fill=OLIVE_LT)
    d.rectangle((21, 4, 25, 6), fill=RED_MD)  # warhead 1
    d.rectangle((18, 7, 22, 9), fill=RED_MD)  # warhead 2
    # 3 heavy tires
    for wx in (8, 22, 32):
        d.ellipse((wx - 3, 17, wx + 3, 23), fill=DARK_WHEEL)
        d.ellipse((wx - 1, 19, wx + 1, 21), fill=STEEL_LT)
    save_pixel_sprite("enemy_rocket_truck", img, 84)


def synth_digger_truck() -> None:
    img, d = new_grid(40, 22)
    # Low armored hull + front bulldozer blade facing LEFT
    d.rectangle((11, 8, 36, 15), fill=STEEL_MD)
    d.rectangle((15, 5, 28, 9), fill=OLIVE_MD)
    d.rectangle((16, 6, 21, 8), fill=AMBER_LT)  # slit visor
    # Heavy curved amber bulldozer plow on LEFT
    d.polygon([(2, 16), (5, 7), (12, 8), (11, 17)], fill=AMBER_MD)
    d.line((3, 15, 5, 8), fill=AMBER_LT, width=1)
    # Caterpillar treads
    d.rounded_rectangle((11, 14, 37, 19), radius=2, fill=DARK_WHEEL)
    for tx in range(13, 36, 5):
        d.rectangle((tx, 15, tx + 2, 17), fill=STEEL_LT)
    save_pixel_sprite("enemy_digger_truck", img, 80)


def synth_rolling_mine() -> None:
    img, d = new_grid(22, 22)
    # Spikes at 8 angles
    cx, cy = 11, 11
    for deg in range(0, 360, 45):
        rad = math.radians(deg)
        sx = int(round(cx + math.cos(rad) * 9))
        sy = int(round(cy + math.sin(rad) * 9))
        d.line((cx, cy, sx, sy), fill=STEEL_HI, width=2)
    d.ellipse((5, 5, 17, 17), fill=STEEL_DK)
    d.ellipse((6, 6, 15, 15), fill=STEEL_MD)
    d.ellipse((8, 9, 12, 13), fill=RED_MD)
    d.point((9, 10), fill=AMBER_LT)
    save_pixel_sprite("enemy_rolling_mine", img, 44)


def synth_missile() -> None:
    img, d = new_grid(22, 12)
    # Facing LEFT
    d.rectangle((6, 4, 17, 7), fill=STEEL_HI)
    d.polygon([(2, 5), (6, 4), (6, 7), (2, 6)], fill=RED_MD)  # nose
    d.polygon([(14, 2), (17, 4), (17, 7), (14, 9)], fill=RED_DK)  # tail fins
    d.rectangle((18, 4, 20, 7), fill=AMBER_LT)  # exhaust flame
    save_pixel_sprite("enemy_missile", img, 44)


def synth_goose_segments() -> None:
    # FRONT segment (armored twin nose cannon + cockpit facing LEFT)
    img, d = new_grid(38, 30)
    d.rectangle((4, 15, 16, 17), fill=STEEL_LT)  # nose cannon
    d.polygon([(8, 12), (24, 8), (35, 8), (35, 22), (12, 22)], fill=STEEL_MD)
    d.polygon([(14, 11), (24, 10), (24, 14), (13, 14)], fill=RED_LT)  # crimson cockpit visor
    d.rectangle((26, 4, 34, 8), fill=OLIVE_MD)  # forward rotor mast
    d.rectangle((12, 3, 35, 4), fill=STEEL_HI)  # rotor blade
    d.rectangle((24, 18, 33, 21), fill=AMBER_MD)  # vent stripe
    save_pixel_sprite("goose_front", img, 78)

    # MID segment (heavy reactor + bomb bay)
    img, d = new_grid(38, 30)
    d.rectangle((2, 7, 35, 23), fill=STEEL_MD)
    d.rectangle((4, 9, 33, 13), fill=STEEL_LT)
    d.rectangle((12, 13, 25, 20), fill=AMBER_DK)
    d.ellipse((15, 14, 22, 19), fill=CYAN_MD)  # glowing core reactor
    d.rectangle((8, 22, 29, 25), fill=STEEL_DK)  # ventral launcher
    save_pixel_sprite("goose_mid", img, 78)

    # TAIL segment (rear twin-rotor + thruster boom)
    img, d = new_grid(38, 30)
    d.polygon([(2, 8), (22, 8), (34, 13), (34, 18), (18, 22), (2, 22)], fill=STEEL_MD)
    d.polygon([(25, 4), (35, 4), (31, 14), (24, 14)], fill=OLIVE_MD)  # tail fin
    d.rectangle((4, 3, 27, 4), fill=STEEL_HI)  # rear rotor blade
    d.rectangle((8, 5, 14, 8), fill=STEEL_DK)
    d.rectangle((32, 14, 36, 17), fill=AMBER_LT)  # thruster nozzle
    save_pixel_sprite("goose_tail", img, 78)


def synth_bosses() -> None:
    # 1. Goliath Gunship (192w, facing LEFT)
    img, d = new_grid(96, 48)
    d.rectangle((8, 24, 24, 27), fill=STEEL_LT)  # nose autocannon
    d.polygon([(14, 20), (36, 13), (78, 13), (90, 21), (78, 32), (24, 32)], fill=OLIVE_MD)
    d.line((22, 19, 80, 19), fill=OLIVE_LT, width=1)  # upper hull highlight
    d.line((26, 26, 76, 26), fill=OLIVE_DK, width=1)  # armor seam
    for rx in range(28, 76, 8):
        d.point((rx, 24), fill=STEEL_LT)  # rivets
        d.line((rx, 15, rx, 20), fill=OLIVE_DK, width=1)
    d.polygon([(22, 17), (38, 15), (38, 21), (20, 21)], fill=CYAN_MD)  # armored canopy
    d.line((23, 17, 36, 16), fill=CYAN_LT, width=1)
    d.rectangle((36, 31, 66, 38), fill=STEEL_DK)  # belly rocket bay
    for rx in range(38, 64, 6):
        d.rectangle((rx, 33, rx + 3, 36), fill=RED_MD)
    # Twin rotors
    d.rectangle((18, 7, 54, 9), fill=STEEL_HI)
    d.rectangle((34, 9, 38, 13), fill=STEEL_DK)
    d.rectangle((56, 7, 92, 9), fill=STEEL_HI)
    d.rectangle((72, 9, 76, 13), fill=STEEL_DK)
    d.rectangle((84, 16, 93, 22), fill=AMBER_LT)  # exhaust
    save_pixel_sprite("boss_gunship", img, 192)

    # 2. Iron Crawler Train Car (110w, facing LEFT)
    img, d = new_grid(55, 34)
    d.rectangle((3, 12, 51, 25), fill=STEEL_MD)
    d.rectangle((5, 14, 49, 17), fill=STEEL_LT)
    d.rectangle((6, 22, 48, 24), fill=AMBER_MD)  # hazard stripe
    # Elevating flak turret
    d.rectangle((19, 6, 34, 12), fill=OLIVE_MD)
    d.line((20, 8, 7, 4), fill=STEEL_HI, width=2)
    # Heavy armored bogie wheels
    for wx in (10, 20, 34, 44):
        d.ellipse((wx - 3, 25, wx + 3, 31), fill=DARK_WHEEL)
        d.point((wx, 28), fill=STEEL_HI)
    save_pixel_sprite("boss_train_car", img, 110)

    # 3. Iron Crawler Locomotive Engine (124w, facing LEFT)
    img, d = new_grid(62, 38)
    d.polygon([(3, 27), (10, 14), (58, 12), (58, 28)], fill=STEEL_DK)
    d.rectangle((12, 13, 46, 23), fill=STEEL_MD)
    d.rectangle((42, 7, 56, 14), fill=OLIVE_MD)
    d.ellipse((24, 15, 32, 22), fill=RED_MD)  # glowing reactor core
    d.rectangle((26, 17, 30, 20), fill=AMBER_LT)
    d.line((18, 13, 6, 7), fill=STEEL_HI, width=2)
    for wx in (14, 26, 38, 50):
        d.ellipse((wx - 4, 27, wx + 4, 35), fill=DARK_WHEEL)
        d.ellipse((wx - 1, 30, wx + 1, 32), fill=AMBER_MD)
    save_pixel_sprite("boss_train_engine", img, 124)

    # 4. Valkyrie Sky-Carrier (210w, facing LEFT)
    img, d = new_grid(105, 48)
    d.polygon([(6, 20), (24, 12), (88, 10), (99, 18), (94, 30), (20, 30)], fill=STEEL_MD)
    d.rectangle((24, 14, 86, 18), fill=STEEL_LT)  # flight deck
    d.polygon([(62, 6), (82, 6), (86, 13), (58, 13)], fill=OLIVE_MD)  # bridge tower
    d.rectangle((63, 8, 72, 11), fill=CYAN_MD)
    d.rectangle((34, 28, 66, 37), fill=STEEL_DK)  # ventral drone bay
    d.rectangle((38, 31, 62, 35), fill=AMBER_MD)
    d.rectangle((10, 18, 22, 23), fill=RED_MD)  # forward missile pod
    for tx in (94, 97):
        d.rectangle((tx, 19, tx + 4, 23), fill=CYAN_LT)
    save_pixel_sprite("boss_carrier", img, 210)

    # 5. MH-C2 Supercomputer Citadel (196w, facing LEFT)
    img, d = new_grid(98, 96)
    # Main fortified bulkhead
    d.rectangle((28, 18, 92, 78), fill=STEEL_DK)
    d.rectangle((34, 22, 88, 74), fill=STEEL_MD)
    for gx in range(38, 86, 10):
        d.line((gx, 22, gx, 74), fill=STEEL_DK, width=1)
    for gy in range(28, 72, 12):
        d.line((34, gy, 88, gy), fill=STEEL_DK, width=1)
    # Upper & lower shielded power pylons on left flank
    for py in (14, 68):
        d.rectangle((10, py, 34, py + 14), fill=STEEL_LT)
        d.rectangle((13, py + 3, 24, py + 11), fill=CYAN_MD)
        d.rectangle((15, py + 5, 20, py + 9), fill=CYAN_LT)
    # Pulsing central AI Core
    d.ellipse((42, 34, 72, 62), fill=RED_DK)
    d.ellipse((46, 38, 68, 58), fill=RED_MD)
    d.ellipse((52, 44, 62, 52), fill=AMBER_LT)
    # Conduit pipes
    d.rectangle((28, 22, 46, 25), fill=AMBER_MD)
    d.rectangle((28, 71, 46, 74), fill=AMBER_MD)
    save_pixel_sprite("boss_citadel", img, 196)


def synth_pickups_and_vfx() -> None:
    # Orange Pod intact
    img, d = new_grid(22, 16)
    d.rectangle((2, 11, 19, 14), fill=STEEL_DK)
    d.pieslice((3, 3, 18, 17), 180, 360, fill=AMBER_MD)
    d.pieslice((6, 5, 15, 14), 200, 330, fill=AMBER_LT)
    save_pixel_sprite("pod_orange_intact", img, 44)

    # Orange Pod cracked
    img, d = new_grid(22, 16)
    d.rectangle((2, 11, 19, 14), fill=STEEL_DK)
    d.polygon([(3, 11), (5, 6), (9, 8), (10, 11)], fill=AMBER_DK)
    d.polygon([(12, 11), (13, 7), (17, 6), (18, 11)], fill=AMBER_DK)
    d.rectangle((9, 8, 12, 11), fill=CYAN_MD)
    save_pixel_sprite("pod_orange_cracked", img, 44)

    # Shield Orb
    img, d = new_grid(22, 22)
    d.ellipse((3, 3, 18, 18), fill=CYAN_DK)
    d.ellipse((5, 5, 16, 16), fill=CYAN_MD)
    d.ellipse((7, 7, 13, 12), fill=CYAN_LT)
    save_pixel_sprite("orb_shield", img, 44)

    # Weapon Core pickup
    img, d = new_grid(22, 22)
    d.polygon([(11, 2), (19, 11), (11, 19), (2, 11)], fill=AMBER_DK)
    d.polygon([(11, 4), (17, 11), (11, 17), (4, 11)], fill=AMBER_MD)
    d.ellipse((8, 8, 13, 13), fill=AMBER_LT)
    d.point((10, 10), fill=(255, 255, 255, 255))
    save_pixel_sprite("pickup_weapon_core", img, 44)

    # Player bullet (bright cyan/amber bolt facing RIGHT)
    img, d = new_grid(14, 6)
    d.rectangle((1, 2, 10, 3), fill=AMBER_LT)
    d.rectangle((7, 1, 12, 4), fill=CYAN_LT)
    save_pixel_sprite("bullet_player", img, 24)

    # Enemy bullet (crimson/amber plasma orb)
    img, d = new_grid(10, 10)
    d.ellipse((1, 1, 8, 8), fill=RED_MD)
    d.ellipse((3, 3, 6, 6), fill=AMBER_LT)
    save_pixel_sprite("bullet_enemy", img, 20)

    # Shrapnel bolt (glowing cyan star-shard)
    img, d = new_grid(14, 14)
    d.polygon([(7, 1), (9, 5), (13, 7), (9, 9), (7, 13), (5, 9), (1, 7), (5, 5)], fill=CYAN_MD)
    d.ellipse((5, 5, 8, 8), fill=CYAN_LT)
    save_pixel_sprite("shrapnel_bolt", img, 28)

    # 3 Explosion frames
    # Frame 1: tight bright flash core
    img, d = new_grid(28, 28)
    d.ellipse((6, 6, 21, 21), fill=RED_MD)
    d.ellipse((8, 8, 19, 19), fill=AMBER_MD)
    d.ellipse((10, 10, 17, 17), fill=AMBER_LT)
    save_pixel_sprite("fx_explosion_1", img, 76)

    # Frame 2: expanding multi-lobe fireball
    img, d = new_grid(36, 36)
    for ox, oy, r in ((18, 18, 12), (10, 12, 7), (25, 13, 7), (12, 24, 7), (24, 24, 6)):
        d.ellipse((ox - r, oy - r, ox + r, oy + r), fill=RED_MD)
    for ox, oy, r in ((18, 18, 8), (12, 14, 4), (23, 15, 4)):
        d.ellipse((ox - r, oy - r, ox + r, oy + r), fill=AMBER_MD)
    d.ellipse((14, 14, 22, 22), fill=AMBER_LT)
    save_pixel_sprite("fx_explosion_2", img, 92)

    # Frame 3: dissipating smoke ring + ember sparks
    img, d = new_grid(40, 40)
    for ox, oy, r in ((11, 12, 6), (28, 11, 6), (9, 25, 6), (29, 27, 6), (20, 8, 5), (20, 31, 5)):
        d.ellipse((ox - r, oy - r, ox + r, oy + r), fill=STEEL_DK)
    for ox, oy in ((14, 16), (25, 17), (18, 24), (22, 13)):
        d.rectangle((ox, oy, ox + 2, oy + 2), fill=AMBER_MD)
    save_pixel_sprite("fx_explosion_3", img, 96)


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    make_gold_copters()
    synth_clamshell()
    synth_rocket_truck()
    synth_digger_truck()
    synth_rolling_mine()
    synth_missile()
    synth_goose_segments()
    synth_bosses()
    synth_pickups_and_vfx()
    print("Synthesized all 16-bit fallback sprites.")


if __name__ == "__main__":
    main()
