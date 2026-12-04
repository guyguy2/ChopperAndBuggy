#!/usr/bin/env python3
"""
16-bit Sprite & Backdrop Processor for Chopper & Buggy.
- Backdrops (bg_*): resized to 1024x576, 0.74x brightness attenuation + vignette.
- Roadbeds (road_*): cropped horizontally to 512x96 + seamless wrap cross-fade.
- Sprites: corner BFS #FF00FF flood-fill alpha-cut, interior magenta cutout,
  2px edge despill, tight-crop + aspect-preserving resize, and dark checkerboard QA contact sheet.
"""

from __future__ import annotations

import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/a1bbcd92-79cc-44f4-a9fe-066501c44d8a"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "sprite_contact_sheet.png")

BACKDROPS = ["bg_desert", "bg_city", "bg_snow", "bg_fortress"]
ROADS = ["road_desert", "road_city", "road_snow", "road_fortress"]

# (prefix, target_width_px) - aspect preserved
SPRITES: dict[str, int] = {
    "heli_body_1": 96,
    "heli_body_2": 96,
    "buggy_body_1": 76,
    "buggy_body_2": 76,
    "buggy_turret": 44,
    "shield_bubble": 112,
    "enemy_copter_green_1": 68,
    "enemy_copter_green_2": 68,
    "enemy_copter_gold_1": 68,
    "enemy_copter_gold_2": 68,
    "enemy_clamshell_closed": 64,
    "enemy_clamshell_open": 68,
    "enemy_tank": 84,
    "enemy_rocket_truck": 84,
    "enemy_digger_truck": 80,
    "enemy_rolling_mine": 44,
    "enemy_missile": 44,
    "goose_front": 78,
    "goose_mid": 78,
    "goose_tail": 78,
    "boss_gunship": 192,
    "boss_train_car": 110,
    "boss_train_engine": 124,
    "boss_carrier": 210,
    "boss_citadel": 196,
    "pod_orange_intact": 44,
    "pod_orange_cracked": 44,
    "orb_shield": 44,
    "pickup_weapon_core": 44,
    "bullet_player": 24,
    "bullet_enemy": 20,
    "shrapnel_bolt": 28,
    "fx_explosion_1": 76,
    "fx_explosion_2": 92,
    "fx_explosion_3": 96,
}


def find_latest(name: str) -> str:
    if name == "shield_bubble":
        v2 = sorted(glob.glob(os.path.join(ART_DIR, "shield_bubble_v2_*.jpg")))
        if v2:
            return v2[-1]
    matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg")))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name}")
    return matches[-1]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    if name == "bg_desert":
        # Fix double-horizon in generated image by using the upper sunset sky + mesas (top 36%)
        # over a deep twilight canyon silhouette band so gameplay sky stays clean and high-contrast.
        iw, ih = img.size
        upper = img.crop((0, 0, iw, int(ih * 0.36))).resize((1024, 450), Image.Resampling.LANCZOS)
        canvas = Image.new("RGB", (1024, 576), (26, 22, 34))
        canvas.paste(upper, (0, 0))
        # Smooth gradient blend from bottom mesa shadow into dark lower desert floor
        c_arr = np.array(canvas, dtype=np.float32)
        base_row = c_arr[446:450, :, :].mean(axis=0, keepdims=True)
        for y in range(448, 576):
            t = (y - 448) / float(576 - 448)
            c_arr[y] = base_row * (1.0 - t) + np.array([22.0, 18.0, 26.0]) * t
        img = Image.fromarray(np.clip(c_arr, 0, 255).astype(np.uint8), mode="RGB")
    else:
        img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.74)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.28 * (nx * nx * 0.55 + ny * ny * 0.45), 0.58, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def process_road(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    # Crop the lower 42% roadbed band and resize to 512x96
    iw, ih = img.size
    band = img.crop((0, int(ih * 0.52), iw, ih)).resize((512, 96), Image.Resampling.LANCZOS)
    arr = np.array(band, dtype=np.float32)
    w = arr.shape[1]
    # Shift by half-width and cross-fade a 48px band across the seam so left/right tile seamlessly
    shifted = np.roll(arr, w // 2, axis=1)
    blend_w = 48
    half = w // 2
    for dx in range(-blend_w, blend_w):
        col = (half + dx) % w
        alpha = (dx + blend_w) / float(2 * blend_w)
        # Smoothstep blend between left side and wrapped right side
        s = alpha * alpha * (3.0 - 2.0 * alpha)
        mirror_col = (col + w // 2) % w
        shifted[:, col] = shifted[:, col] * (1.0 - 0.5 * (1.0 - abs(2.0 * s - 1.0))) + arr[:, mirror_col] * (0.5 * (1.0 - abs(2.0 * s - 1.0)))
    # Also enforce direct edge match across x=0 and x=w-1
    edge_blend = 24
    orig = shifted.copy()
    for i in range(edge_blend):
        t = i / float(edge_blend)
        w_l = 0.5 * (1.0 - t)
        shifted[:, i] = orig[:, i] * (1.0 - w_l) + orig[:, w - 1 - i] * w_l
        shifted[:, w - 1 - i] = orig[:, w - 1 - i] * (1.0 - w_l) + orig[:, i] * w_l
    out = Image.fromarray(np.clip(shifted, 0, 255).astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_w: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    # 1. Seed perimeter pixels and run 4-neighbor BFS flood-fill
    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    # 2. Interior pure-magenta pass for enclosed cutouts (skids, masts, roll-cages)
    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0)
        | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1)
        | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 3. 2-pixel edge despill to remove pink JPEG anti-aliasing halos
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated
            | np.roll(dilated, -1, axis=0)
            | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1)
            | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    # 4. Tight-crop with 2px pad and resize to target width
    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.width > 0:
        nh = max(1, int(round(out.height * (target_w / float(out.width)))))
        out = out.resize((target_w, nh), Image.Resampling.LANCZOS)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def build_contact_sheet(items: list[tuple[str, Image.Image]]) -> None:
    cols = 6
    cell_w, cell_h = 220, 170
    rows = (len(items) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (28, 20, 18))
    draw = ImageDraw.Draw(sheet)

    # Dark checkerboard background (#1C1412 / #2C201C)
    tile = 16
    for y in range(0, sheet.height, tile):
        for x in range(0, sheet.width, tile):
            if ((x // tile) + (y // tile)) % 2 == 1:
                draw.rectangle((x, y, x + tile - 1, y + tile - 1), fill=(44, 32, 28))

    for idx, (label, img) in enumerate(items):
        r = idx // cols
        c = idx % cols
        cx = c * cell_w
        cy = r * cell_h
        draw.rectangle((cx + 2, cy + 2, cx + cell_w - 3, cy + cell_h - 3), outline=(70, 82, 110))
        thumb = img.copy()
        thumb.thumbnail((cell_w - 20, cell_h - 36), Image.Resampling.LANCZOS)
        px = cx + (cell_w - thumb.width) // 2
        py = cy + 8 + (cell_h - 36 - thumb.height) // 2
        if thumb.mode == "RGBA":
            sheet.paste(thumb, (px, py), thumb)
        else:
            sheet.paste(thumb, (px, py))
        draw.text((cx + 8, cy + cell_h - 20), label[:26], fill=(248, 250, 252))

    os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)
    sheet.save(CONTACT_PATH, optimize=True)
    print(f"Contact sheet written: {CONTACT_PATH}")


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    missing: list[str] = []

    for name in BACKDROPS:
        try:
            process_backdrop(name)
        except FileNotFoundError:
            missing.append(name)

    for name in ROADS:
        try:
            process_road(name)
        except FileNotFoundError:
            missing.append(name)

    for name, target_w in SPRITES.items():
        try:
            process_sprite(name, target_w)
        except FileNotFoundError:
            missing.append(name)

    rebuild_contact_sheet_from_out_dir()
    print(f"Processed generated assets. Deferred to fallback ({len(missing)}): {missing}")


def rebuild_contact_sheet_from_out_dir() -> None:
    qa_items: list[tuple[str, Image.Image]] = []
    for name in BACKDROPS + ROADS + list(SPRITES.keys()):
        p = os.path.join(OUT_DIR, f"{name}.png")
        if os.path.exists(p):
            qa_items.append((name, Image.open(p)))
    build_contact_sheet(qa_items)
    print(f"Contact sheet includes {len(qa_items)} total PNG assets.")


if __name__ == "__main__":
    main()
