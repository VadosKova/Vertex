import numpy as np
from django.test import SimpleTestCase

from .services.glb import build_placeholder_glb
from .services.template import build_avatar_glb, template_available
from .services.tryon import _split, build_tryon_glb, heatmap_colors, reachable_names, zone_weights

H = 1.7
PARAMS = {"chest": 0.0, "waist": 0.0, "hips": 0.0, "shoulders": 0.0, "bmi": 22.0, "body_type_bias": 0.0, "height_m": 1.7}
ZONES = [{"zone": "chest", "status": "perfect", "color": "#22C55E"}, {"zone": "waist", "status": "tight", "color": "#EF4444"},
         {"zone": "hips", "status": "loose", "color": "#FACC15"}]


def points(*xyz):
    return np.array([[x * H, y * H, 0.0] for x, y in xyz])


def dominant(weights, i):
    return max(weights, key=lambda k: weights[k][i])


class ZoneWeightsTests(SimpleTestCase):
    def test_tops_split_the_torso_into_bands(self):
        w = zone_weights("tee", points((0, 0.715), (0, 0.625), (0, 0.535), (0, 0.79), (0.25, 0.78)), H)
        self.assertEqual([dominant(w, i) for i in range(5)], ["chest", "waist", "hips", "shoulders", "sleeve"])

    def test_jeans_have_waist_hips_and_leg_length(self):
        w = zone_weights("jeans", points((0, 0.57), (0, 0.50), (0.05, 0.2)), H)
        self.assertEqual([dominant(w, i) for i in range(3)], ["waist", "hips", "inseam"])

    def test_dress_skirt_belongs_to_the_hips(self):
        w = zone_weights("dress", points((0.1, 0.40), (0.15, 0.33)), H)
        self.assertEqual([dominant(w, i) for i in range(2)], ["hips", "hips"])
        self.assertEqual(zone_weights("dress", points((0.25, 0.78)), H)["sleeve"].max(), 0.0)

    def test_weights_stay_between_zero_and_one(self):
        rng = np.random.default_rng(1)
        pos = rng.uniform([-0.3, 0.2, -0.2], [0.3, 1.5, 0.2], size=(300, 3))
        for kind in ("tee", "hoodie", "jeans", "dress"):
            for values in zone_weights(kind, pos, H).values():
                self.assertTrue(((values >= 0) & (values <= 1.0000001)).all(), kind)


class HeatmapColorsTests(SimpleTestCase):
    def test_zone_statuses_paint_their_own_band(self):
        c = heatmap_colors("tee", points((0, 0.715), (0, 0.625), (0, 0.535)), H, ZONES)
        chest, waist, hips = c[0, :3].astype(int), c[1, :3].astype(int), c[2, :3].astype(int)
        self.assertGreater(chest[1], chest[0])
        self.assertGreater(waist[0], waist[1])
        self.assertGreater(hips[0], 200)
        self.assertGreater(hips[1], 150)

    def test_colours_are_rgba_bytes(self):
        c = heatmap_colors("tee", points((0, 0.715), (0, 0.6)), H, ZONES)
        self.assertEqual((c.dtype, c.shape), (np.uint8, (2, 4)))
        self.assertTrue((c[:, 3] == 255).all())

    def test_no_matching_zone_gives_none(self):
        self.assertIsNone(heatmap_colors("tee", points((0, 0.7)), H, [{"zone": "inseam", "status": "loose", "color": "#FACC15"}]))
        self.assertIsNone(heatmap_colors("tee", points((0, 0.7)), H, []))

    def test_zone_without_status_is_neutral_grey(self):
        c = heatmap_colors("tee", points((0.25, 0.78)), H, ZONES)
        self.assertLess(abs(int(c[0, 0]) - int(c[0, 1])), 40)


class BuildTryonGlbTests(SimpleTestCase):
    def setUp(self):
        if not (template_available("female") and template_available("male")):
            self.skipTest("немає шаблонів у avatars/assets")

    def scene(self, glb):
        doc, binary = _split(glb)
        return doc, binary, reachable_names(doc)

    def test_only_the_chosen_garments_stay_in_the_scene(self):
        base = build_avatar_glb("female", PARAMS)
        _, _, before = self.scene(base)
        self.assertTrue({"tee_female", "hoodie_female", "jeans_female", "dress_female"} <= set(before))
        _, _, after = self.scene(build_tryon_glb(base, [{"garment": "tee", "targets": None, "zones": []}]))
        self.assertIn("tee_female", after)
        self.assertFalse({"hoodie_female", "jeans_female", "dress_female"} & set(after))
        self.assertIn("HairCap", after)

    def test_size_targets_get_the_weights_and_body_fit_is_kept(self):
        base = build_avatar_glb("male", {**PARAMS, "waist": 0.05})
        doc, _, _ = self.scene(build_tryon_glb(base, [{"garment": "tee", "targets": {"XS": 0.0, "6XL": 0.4}, "zones": []}]))
        tee = next(m for m in doc["meshes"] if (m.get("extras") or {}).get("targetNames", [""])[0].startswith("tee_male"))
        w = dict(zip(tee["extras"]["targetNames"], tee["weights"]))
        self.assertEqual(w["tee_male_6XL"], 0.4)
        self.assertGreater(w["tee_male_B_waist"], 0)

    def test_heatmap_adds_colour_attribute_only_when_asked(self):
        base = build_avatar_glb("female", PARAMS)
        items = [{"garment": "tee", "targets": None, "zones": ZONES}]
        doc, binary, _ = self.scene(build_tryon_glb(base, items, heatmap=False))
        self.assertNotIn("COLOR_0", str(doc["meshes"]))
        doc, binary, _ = self.scene(build_tryon_glb(base, items, heatmap=True))
        tee = next(n for n in doc["nodes"] if n.get("name") == "tee_female")
        attr = doc["meshes"][tee["mesh"]]["primitives"][0]["attributes"]["COLOR_0"]
        acc = doc["accessors"][attr]
        self.assertEqual((acc["type"], acc["componentType"], acc["normalized"]), ("VEC4", 5121, True))
        view = doc["bufferViews"][acc["bufferView"]]
        self.assertEqual(view["byteLength"], acc["count"] * 4)
        self.assertEqual(doc["buffers"][0]["byteLength"], len(binary))
        self.assertLessEqual(view["byteOffset"] + view["byteLength"], len(binary))

    def test_the_input_avatar_is_not_modified(self):
        base = build_avatar_glb("female", PARAMS)
        copy = bytes(base)
        build_tryon_glb(base, [{"garment": "dress", "targets": None, "zones": ZONES}], heatmap=True)
        self.assertEqual(base, copy)

    def test_placeholder_avatar_is_returned_unchanged(self):
        placeholder = build_placeholder_glb(1.8, 0.45, 0.3, extras={})
        self.assertEqual(build_tryon_glb(placeholder, [{"garment": "tee", "targets": None, "zones": ZONES}], heatmap=True), placeholder)
