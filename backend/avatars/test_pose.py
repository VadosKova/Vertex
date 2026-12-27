import numpy as np
from django.test import SimpleTestCase

from .services.pose import POSE_SWITCH_SECONDS, node_world_matrices
from .services.template import _read, build_avatar_glb, template_available, template_path
from .services.tryon import _split

PARAMS = {"chest": 0.0, "waist": 0.0, "hips": 0.0, "shoulders": 0.0, "bmi": 22.0, "body_type_bias": 0.0, "height_m": 1.7}


def node(doc, name):
    return next(i for i, n in enumerate(doc["nodes"]) if n.get("name") == name)


def read_accessor(doc, binary, index, count_components):
    acc = doc["accessors"][index]
    view = doc["bufferViews"][acc["bufferView"]]
    start = view.get("byteOffset", 0) + acc.get("byteOffset", 0)
    return np.frombuffer(binary, dtype="<f4", count=acc["count"] * count_components, offset=start).reshape(-1, count_components)


class StandardPoseTests(SimpleTestCase):
    def setUp(self):
        for gender in ("female", "male"):
            if not template_available(gender):
                self.skipTest("немає шаблонів у avatars/assets")

    def avatar(self, gender):
        doc, binary = _split(build_avatar_glb(gender, PARAMS))
        return doc, binary

    def test_a_pose_switch_animation_is_added(self):
        for gender in ("female", "male"):
            doc, _ = self.avatar(gender)
            self.assertEqual([a["name"] for a in doc["animations"]], ["pose_switch"])
            self.assertEqual(len(doc["animations"][0]["channels"]), 6)

    def test_keyframes_run_from_standard_pose_to_the_template_t_pose(self):
        for gender in ("female", "male"):
            doc, binary = self.avatar(gender)
            template, _ = _read(str(template_path(gender)), template_path(gender).stat().st_mtime)
            anim = doc["animations"][0]
            for channel in anim["channels"]:
                sampler = anim["samplers"][channel["sampler"]]
                times = read_accessor(doc, binary, sampler["input"], 1).ravel()
                values = read_accessor(doc, binary, sampler["output"], 4)
                self.assertEqual(times.tolist(), [0.0, np.float32(POSE_SWITCH_SECONDS)])
                rest = template["nodes"][channel["target"]["node"]].get("rotation", [0, 0, 0, 1])
                np.testing.assert_allclose(values[1], rest, atol=1e-6)
                np.testing.assert_allclose(values[0], doc["nodes"][channel["target"]["node"]]["rotation"], atol=1e-6)
                self.assertGreater(float(values[0] @ values[1]), 0)

    def test_default_pose_has_the_arms_down_along_the_body(self):
        for gender in ("female", "male"):
            doc, _ = self.avatar(gender)
            world, _ = node_world_matrices(doc)
            for side in ("Left", "Right"):
                shoulder = world(node(doc, f"mixamorig:{side}Arm"))[:3, 3]
                hand = world(node(doc, f"mixamorig:{side}Hand"))[:3, 3]
                self.assertLess(hand[1], shoulder[1] - 0.40, gender)
                self.assertLess(abs(hand[0] - shoulder[0]), 0.20)
                self.assertLess(abs(hand[2] - shoulder[2]), 0.20)

    def test_only_the_arm_chain_is_rotated(self):
        template, _ = _read(str(template_path("female")), template_path("female").stat().st_mtime)
        doc, _ = self.avatar("female")
        changed = {n["name"] for n, t in zip(doc["nodes"], template["nodes"]) if n.get("rotation") != t.get("rotation")}
        self.assertEqual(changed, {f"mixamorig:{s}{p}" for s in ("Left", "Right") for p in ("Shoulder", "Arm", "ForeArm")})

    def test_the_binary_part_stays_consistent(self):
        doc, binary = self.avatar("male")
        self.assertEqual(doc["buffers"][0]["byteLength"], len(binary))
        for acc in doc["accessors"]:
            if "bufferView" in acc and not acc.get("sparse"):
                view = doc["bufferViews"][acc["bufferView"]]
                self.assertLessEqual(view.get("byteOffset", 0) + view["byteLength"], len(binary))
        anim_in = doc["accessors"][doc["animations"][0]["samplers"][0]["input"]]
        self.assertEqual((anim_in["min"], anim_in["max"]), ([0.0], [POSE_SWITCH_SECONDS]))
