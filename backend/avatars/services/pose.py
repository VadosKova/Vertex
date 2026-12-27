import math
import struct

import numpy as np

POSE_SWITCH_SECONDS = 0.6
ARM_OUT_DEG = 12.0
FOREARM_FORWARD_DEG = 8.0
CLAVICLE_DEG = 12.0
SIDES = ("Left", "Right")


def _quat_to_mat(q):
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def _mat_to_quat(R):
    t = np.trace(R)
    if t > 0:
        s = math.sqrt(t + 1.0) * 2
        q = [(R[2, 1] - R[1, 2]) / s, (R[0, 2] - R[2, 0]) / s, (R[1, 0] - R[0, 1]) / s, 0.25 * s]
    elif R[0, 0] > R[1, 1] and R[0, 0] > R[2, 2]:
        s = math.sqrt(1.0 + R[0, 0] - R[1, 1] - R[2, 2]) * 2
        q = [0.25 * s, (R[0, 1] + R[1, 0]) / s, (R[0, 2] + R[2, 0]) / s, (R[2, 1] - R[1, 2]) / s]
    elif R[1, 1] > R[2, 2]:
        s = math.sqrt(1.0 + R[1, 1] - R[0, 0] - R[2, 2]) * 2
        q = [(R[0, 1] + R[1, 0]) / s, 0.25 * s, (R[1, 2] + R[2, 1]) / s, (R[0, 2] - R[2, 0]) / s]
    else:
        s = math.sqrt(1.0 + R[2, 2] - R[0, 0] - R[1, 1]) * 2
        q = [(R[0, 2] + R[2, 0]) / s, (R[1, 2] + R[2, 1]) / s, 0.25 * s, (R[1, 0] - R[0, 1]) / s]
    q = np.array(q) / np.linalg.norm(q)
    return q


def _rot_between(a, b):
    a = a / np.linalg.norm(a)
    b = b / np.linalg.norm(b)
    v = np.cross(a, b)
    c = float(a @ b)
    s = np.linalg.norm(v)
    if s < 1e-9:
        return np.eye(3)
    k = v / s
    K = np.array([[0, -k[2], k[1]], [k[2], 0, -k[0]], [-k[1], k[0], 0]])
    ang = math.atan2(s, c)
    return np.eye(3) + math.sin(ang) * K + (1 - math.cos(ang)) * K @ K


def _rot_z(angle):
    c, s = math.cos(angle), math.sin(angle)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def node_world_matrices(doc):
    nodes = doc["nodes"]
    parent = {}
    for i, n in enumerate(nodes):
        for c in n.get("children", []):
            parent[c] = i
    cache = {}

    def world(i):
        if i in cache:
            return cache[i]
        n = nodes[i]
        if "matrix" in n:
            local = np.array(n["matrix"]).reshape(4, 4).T
        else:
            local = np.eye(4)
            R = _quat_to_mat(n.get("rotation", [0, 0, 0, 1])) * np.array(n.get("scale", [1, 1, 1]))
            local[:3, :3] = R
            local[:3, 3] = n.get("translation", [0, 0, 0])
        cache[i] = (world(parent[i]) if i in parent else np.eye(4)) @ local
        return cache[i]

    return world, parent


def _rotation_of(M):
    R = M[:3, :3]
    return R / np.linalg.norm(R[:, 0])


def _by_name(doc, name):
    for i, n in enumerate(doc["nodes"]):
        if n.get("name") == name:
            return i
    return None


def add_standard_pose(doc: dict, binary: bytes, arm_out_deg=ARM_OUT_DEG, clavicle_deg=CLAVICLE_DEG):
    world, parent = node_world_matrices(doc)
    channels = []
    for side in SIDES:
        sh, arm, fore, hand = (_by_name(doc, f"mixamorig:{side}{part}") for part in ("Shoulder", "Arm", "ForeArm", "Hand"))
        if None in (sh, arm, fore, hand):
            return binary
        sign = 1.0 if world(arm)[0, 3] > 0 else -1.0
        Rsh, Rarm, Rfore = (_rotation_of(world(j)) for j in (sh, arm, fore))
        Rpar = _rotation_of(world(parent[sh])) if sh in parent else np.eye(3)

        Rc = _rot_z(-sign * math.radians(clavicle_deg))
        Rsh_new = Rc @ Rsh

        v = world(fore)[:3, 3] - world(arm)[:3, 3]
        target = np.array([sign * math.sin(math.radians(arm_out_deg)), -math.cos(math.radians(arm_out_deg)), 0.0])
        Ra = _rot_between(Rc @ v, target)
        Rarm_new = Ra @ Rc @ Rarm

        u = world(hand)[:3, 3] - world(fore)[:3, 3]
        fore_dir = target + np.array([0.0, 0.0, math.sin(math.radians(FOREARM_FORWARD_DEG))])
        Rf = _rot_between(Ra @ Rc @ u, fore_dir)
        Rfore_new = Rf @ Ra @ Rc @ Rfore
        for node, R_world_new, R_parent_new in ((sh, Rsh_new, Rpar), (arm, Rarm_new, Rsh_new), (fore, Rfore_new, Rarm_new)):
            rest_q = np.array(doc["nodes"][node].get("rotation", [0, 0, 0, 1]), dtype=float)
            std_q = _mat_to_quat(R_parent_new.T @ R_world_new)
            if float(std_q @ rest_q) < 0:
                std_q = -std_q
            channels.append((node, std_q, rest_q))

    binary = binary + b"\x00" * (-len(binary) % 4)
    times = np.array([0.0, POSE_SWITCH_SECONDS], dtype="<f4")
    start = len(binary)
    chunks = [times.tobytes()]
    for _, std_q, rest_q in channels:
        chunks.append(np.array([std_q, rest_q], dtype="<f4").tobytes())
    blob = b"".join(chunks)
    binary += blob
    doc["bufferViews"].append({"buffer": 0, "byteOffset": start, "byteLength": len(blob)})
    view = len(doc["bufferViews"]) - 1
    doc["accessors"].append({"bufferView": view, "byteOffset": 0, "componentType": 5126, "count": 2, "type": "SCALAR",
                             "min": [0.0], "max": [POSE_SWITCH_SECONDS]})
    time_acc = len(doc["accessors"]) - 1
    samplers, anim_channels = [], []
    for k, (node, std_q, rest_q) in enumerate(channels):
        doc["accessors"].append({"bufferView": view, "byteOffset": 8 + 32 * k, "componentType": 5126, "count": 2, "type": "VEC4"})
        samplers.append({"input": time_acc, "output": len(doc["accessors"]) - 1, "interpolation": "LINEAR"})
        anim_channels.append({"sampler": k, "target": {"node": node, "path": "rotation"}})
        doc["nodes"][node]["rotation"] = [round(float(x), 7) for x in std_q]
    doc.setdefault("animations", []).append({"name": "pose_switch", "samplers": samplers, "channels": anim_channels})
    doc["buffers"][0]["byteLength"] = len(binary)
    return binary
