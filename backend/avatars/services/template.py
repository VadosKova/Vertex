import copy
import json
import struct
from functools import lru_cache
from pathlib import Path

from django.conf import settings

from .pose import add_standard_pose

BODY_TARGETS = ("mass_minus", "mass_plus", "shoulders", "chest", "waist", "hips")

AMPLITUDE = {
    "female": {"chest": 0.250, "waist": 0.244, "hips": 0.250, "shoulders": 0.200},
    "male": {"chest": 0.203, "waist": 0.141, "hips": 0.250, "shoulders": 0.184},
}

MASS_BMI_REF = 22.0
MASS_BMI_SPAN = 6.0
MASS_GAIN = 0.5


def template_dir() -> Path:
    return Path(getattr(settings, "AVATAR_TEMPLATE_DIR", Path(__file__).resolve().parent.parent / "assets"))


def template_path(gender: str) -> Path:
    return template_dir() / f"{gender}.glb"


def template_available(gender: str) -> bool:
    return template_path(gender).is_file()


def _clamp(value, lo=-1.0, hi=1.0):
    return max(lo, min(hi, value))


def morph_weights(gender: str, params: dict) -> dict:
    amp = AMPLITUDE[gender]
    weights = {k: round(_clamp(params.get(k, 0.0) / amp[k]), 3) for k in amp}
    mass = (params.get("bmi", MASS_BMI_REF) - MASS_BMI_REF) / MASS_BMI_SPAN * MASS_GAIN + params.get("body_type_bias", 0.0)
    mass = _clamp(mass)
    weights["mass_plus"] = round(max(mass, 0.0), 3)
    weights["mass_minus"] = round(max(-mass, 0.0), 3)
    return weights


def _body_key(target_name: str):
    for key in BODY_TARGETS:
        if target_name.endswith("_" + key):
            return key
    return None


@lru_cache(maxsize=4)
def _read(path: str, mtime: float):
    data = Path(path).read_bytes()
    magic, version, _ = struct.unpack("<4sII", data[:12])
    if magic != b"glTF" or version != 2:
        raise ValueError(f"{path}: це не glTF 2.0 (.glb)")
    off, doc, binary = 12, None, b""
    while off < len(data):
        size, kind = struct.unpack("<I4s", data[off:off + 8])
        chunk = data[off + 8:off + 8 + size]
        off += 8 + size
        if kind == b"JSON":
            doc = json.loads(chunk.decode("utf-8"))
        elif kind == b"BIN\x00":
            binary = chunk
    if doc is None:
        raise ValueError(f"{path}: немає JSON-частини")
    return doc, binary


def _pack(doc: dict, binary: bytes) -> bytes:
    js = json.dumps(doc, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    js += b" " * (-len(js) % 4)
    binary += b"\x00" * (-len(binary) % 4)
    total = 12 + 8 + len(js) + 8 + len(binary)
    return (struct.pack("<4sII", b"glTF", 2, total) + struct.pack("<I4s", len(js), b"JSON") + js
            + struct.pack("<I4s", len(binary), b"BIN\x00") + binary)


def _srgb_to_linear(c: float) -> float:
    c /= 255.0
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def build_avatar_glb(gender: str, params: dict, skin_rgb=None) -> bytes:
    path = template_path(gender)
    doc, binary = _read(str(path), path.stat().st_mtime)
    doc = copy.deepcopy(doc)
    weights = morph_weights(gender, params)

    nodes = doc["nodes"]
    body = next(n for n in nodes if "mesh" in n and n.get("name", "").endswith("_body"))
    for node in nodes:
        if "mesh" not in node:
            continue
        mesh = doc["meshes"][node["mesh"]]
        names = (mesh.get("extras") or {}).get("targetNames")
        if not names:
            continue
        values = []
        for name in names:
            if node is body:
                values.append(weights.get(_body_key(name), 0.0))
            elif "_B_" in name:
                values.append(weights.get(name.split("_B_", 1)[1], 0.0))
            else:
                values.append(0.0)
        mesh["weights"] = values

    body_pos = doc["accessors"][doc["meshes"][body["mesh"]]["primitives"][0]["attributes"]["POSITION"]]
    base_height = body_pos["max"][1] - body_pos["min"][1]
    height_m = float(params.get("height_m") or base_height)
    factor = height_m / base_height
    armature = next(n for n in nodes if n.get("name") == "Armature")
    scale = armature.get("scale", [1.0, 1.0, 1.0])
    armature["scale"] = [s * factor for s in scale]

    if skin_rgb:
        material = doc["meshes"][body["mesh"]]["primitives"][0].get("material")
        if material is not None:
            pbr = doc["materials"][material].setdefault("pbrMetallicRoughness", {})
            pbr["baseColorFactor"] = [round(_srgb_to_linear(c), 4) for c in skin_rgb[:3]] + [1.0]

    scene = doc["scenes"][doc.get("scene", 0)]
    scene["extras"] = {"morph": params, "weights": weights, "skin_rgb": skin_rgb, "template": gender,
                       "base_height_m": round(base_height, 4), "height_scale": round(factor, 4)}
    doc["asset"] = {**doc.get("asset", {}), "version": "2.0", "generator": "vertex-backend (template)"}
    binary = add_standard_pose(doc, binary)
    return _pack(doc, binary)
