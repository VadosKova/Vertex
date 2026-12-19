import json
from pathlib import Path

_DATA = json.loads((Path(__file__).resolve().parent / "data" / "garment_morphs.json").read_text(encoding="utf-8"))["garments"]
GARMENT = {"tshirts": "tee", "hoodies": "hoodie", "jeans": "jeans", "dresses": "dress"}


def garment_key(category_slug, avatar_gender):
    base = GARMENT.get(category_slug)
    if base is None:
        return None
    key = f"{base}_{'female' if base == 'dress' else avatar_gender}"
    return key if key in _DATA else None


def morph_weights(category_slug, avatar_gender, zones):
    key = garment_key(category_slug, avatar_gender)
    if key is None:
        return None
    spec = _DATA[key]
    zone = next((z for z in zones if z["zone"] == spec["driver_zone"] and "ease_cm" in z), None)
    if zone is None:
        return None
    delta = zone["ease_cm"] - spec["base_ease_cm"]
    xs = big = 0.0
    if delta >= 0:
        big = min(1.0, delta / spec["delta_6xl_cm"])
    else:
        xs = min(1.0, delta / spec["delta_xs_cm"])
    return {"garment": key, "driver_zone": spec["driver_zone"], "ease_cm": zone["ease_cm"],
            "targets": {"XS": round(xs, 3), "6XL": round(big, 3)}}
