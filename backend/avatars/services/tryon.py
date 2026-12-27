import copy
import json
import struct

import numpy as np

from .template import _pack

ZONE_COLOR_NEUTRAL = (0.82, 0.82, 0.82)
SIZE_TARGETS = ("XS", "6XL")


def _smooth(t):
    t = np.clip(t, 0.0, 1.0)
    return t * t * (3 - 2 * t)


def _band(y, centre, width):
    return np.exp(-(((y - centre) / width) ** 2))


def zone_weights(kind: str, positions: np.ndarray, base_height: float) -> dict:
    y = positions[:, 1] / base_height
    ax = np.abs(positions[:, 0]) / base_height
    if kind == "jeans":
        return {"waist": _band(y, 0.565, 0.030), "hips": _band(y, 0.500, 0.045), "inseam": _smooth((0.445 - y) / 0.05)}
    sleeve = _smooth((ax - 0.10) / 0.03) if kind in ("tee", "hoodie") else np.zeros_like(y)
    body = 1.0 - sleeve
    shoulders = _smooth((y - 0.76) / 0.03) * body
    chest = _band(y, 0.715, 0.040) * body
    waist = _band(y, 0.625, 0.035) * body
    hips = _band(y, 0.535, 0.035) * body
    if kind == "dress":
        hips = np.maximum(hips, _smooth((0.535 - y) / 0.02))
    return {"shoulders": shoulders, "chest": chest, "waist": waist, "hips": hips, "sleeve": sleeve}


def _hex_to_rgb(color: str):
    color = color.lstrip("#")
    return tuple(int(color[i:i + 2], 16) / 255.0 for i in (0, 2, 4))


def heatmap_colors(kind: str, positions: np.ndarray, base_height: float, zones: list):
    weights = zone_weights(kind, positions, base_height)
    palette = {z["zone"]: _hex_to_rgb(z["color"]) for z in zones if z.get("color")}
    names = [n for n in weights if n in palette]
    if not names:
        return None

    all_names = list(weights)
    W = np.stack([weights[n] for n in all_names], axis=1) + 0.02
    C = np.array([palette.get(n, ZONE_COLOR_NEUTRAL) for n in all_names])
    rgb = (W @ C) / W.sum(axis=1, keepdims=True)
    out = np.empty((len(positions), 4), dtype=np.uint8)
    out[:, :3] = np.round(rgb * 255)
    out[:, 3] = 255
    return out


def _read_vec3(doc, binary, index):
    acc = doc["accessors"][index]
    if acc.get("componentType") != 5126 or acc.get("type") != "VEC3" or "bufferView" not in acc:
        raise ValueError("очікувався щільний FLOAT VEC3")
    view = doc["bufferViews"][acc["bufferView"]]
    start = view.get("byteOffset", 0) + acc.get("byteOffset", 0)
    stride = view.get("byteStride") or 12
    raw = np.frombuffer(binary, dtype=np.uint8, count=stride * (acc["count"] - 1) + 12, offset=start)
    return np.lib.stride_tricks.as_strided(raw, shape=(acc["count"], 12), strides=(stride, 1)).copy().view("<f4").reshape(-1, 3)


def _add_color_attribute(doc, binary, primitive, colors):
    binary = binary + b"\x00" * (-len(binary) % 4)
    view = {"buffer": 0, "byteOffset": len(binary), "byteLength": colors.nbytes, "target": 34962}
    doc["bufferViews"].append(view)
    doc["accessors"].append({"bufferView": len(doc["bufferViews"]) - 1, "componentType": 5121, "normalized": True,
                             "count": len(colors), "type": "VEC4"})
    primitive["attributes"]["COLOR_0"] = len(doc["accessors"]) - 1
    binary += colors.tobytes()
    doc["buffers"][0]["byteLength"] = len(binary)
    return binary


def _split(glb: bytes):
    off, doc, binary = 12, None, b""
    while off < len(glb):
        size, kind = struct.unpack("<I4s", glb[off:off + 8])
        chunk = glb[off + 8:off + 8 + size]
        off += 8 + size
        if kind == b"JSON":
            doc = json.loads(chunk.decode("utf-8"))
        elif kind == b"BIN\x00":
            binary = chunk
    return doc, binary


def reachable_names(doc: dict) -> list:
    seen, stack, names = set(), list(doc["scenes"][doc.get("scene", 0)]["nodes"]), []
    while stack:
        i = stack.pop()
        if i in seen:
            continue
        seen.add(i)
        names.append(doc["nodes"][i].get("name"))
        stack.extend(doc["nodes"][i].get("children", []))
    return names


def build_tryon_glb(avatar_glb: bytes, items: list, heatmap: bool = False) -> bytes:
    doc, binary = _split(avatar_glb)
    template = (doc["scenes"][doc.get("scene", 0)].get("extras") or {}).get("template")
    if not template:
        return avatar_glb
    scene = doc["scenes"][doc.get("scene", 0)]

    nodes = doc["nodes"]
    garments = {}
    for index, node in enumerate(nodes):
        if "mesh" not in node:
            continue
        names = (doc["meshes"][node["mesh"]].get("extras") or {}).get("targetNames") or []
        if any(n.endswith("_XS") for n in names):
            garments[node["name"]] = index
    chosen = {}
    for item in items:
        chosen.setdefault(f"{item['garment']}_{template}", item)
    dropped = {v for k, v in garments.items() if k not in chosen}
    scene["nodes"] = [i for i in scene["nodes"] if i not in dropped]
    for node in nodes:
        if "children" in node:
            node["children"] = [i for i in node["children"] if i not in dropped]

    body = next(n for n in nodes if "mesh" in n and n.get("name", "").endswith("_body"))
    base_pos = doc["accessors"][doc["meshes"][body["mesh"]]["primitives"][0]["attributes"]["POSITION"]]
    base_height = base_pos["max"][1] - base_pos["min"][1]

    for name, item in chosen.items():
        if name not in garments:
            continue
        node = nodes[garments[name]]
        mesh = doc["meshes"][node["mesh"]]
        targets = item.get("targets") or {}
        mesh["weights"] = [targets.get(n.rsplit("_", 1)[-1], w) if n.endswith(tuple("_" + t for t in SIZE_TARGETS)) else w
                           for n, w in zip(mesh["extras"]["targetNames"], mesh.get("weights") or [0.0] * len(mesh["extras"]["targetNames"]))]
        if heatmap:
            primitive = mesh["primitives"][0]
            positions = _read_vec3(doc, binary, primitive["attributes"]["POSITION"])
            colors = heatmap_colors(item["garment"], positions, base_height, item.get("zones") or [])
            if colors is not None:
                binary = _add_color_attribute(doc, binary, primitive, colors)
    scene["extras"] = {**(scene.get("extras") or {}), "tryon": {"garments": list(chosen), "heatmap": bool(heatmap)}}
    return _pack(doc, binary)
