import json
import shutil
import struct
import tempfile
from pathlib import Path

from cryptography.fernet import Fernet
from django.core.files.base import ContentFile
from django.test import SimpleTestCase, override_settings
from django.urls import reverse

from .models import AvatarPhoto
from .services.template import (AMPLITUDE, build_avatar_glb, morph_weights, template_available, template_path)
from .tests import BaseTest, make_photo

_TMP = tempfile.mkdtemp()
PARAMS = {"chest": 0.0, "waist": 0.0, "hips": 0.0, "shoulders": 0.0, "bmi": 22.0, "body_type_bias": 0.0, "height_m": 1.7}


def read_doc(glb: bytes) -> dict:
    magic, version, length = struct.unpack("<4sII", glb[:12])
    assert (magic, version, length) == (b"glTF", 2, len(glb))
    size, kind = struct.unpack("<I4s", glb[12:20])
    assert kind == b"JSON"
    return json.loads(glb[20:20 + size].decode("utf-8"))


def mesh_by_node(doc, suffix):
    node = next(n for n in doc["nodes"] if "mesh" in n and n["name"].endswith(suffix))
    return doc["meshes"][node["mesh"]]


class MorphWeightsTests(SimpleTestCase):
    def test_neutral_person_gets_zero_weights(self):
        for gender in ("female", "male"):
            self.assertTrue(all(v == 0 for v in morph_weights(gender, PARAMS).values()), gender)

    def test_weight_is_deviation_divided_by_the_amplitude(self):
        w = morph_weights("female", {**PARAMS, "chest": AMPLITUDE["female"]["chest"] / 2})
        self.assertEqual(w["chest"], 0.5)
        w = morph_weights("male", {**PARAMS, "waist": -AMPLITUDE["male"]["waist"] / 4})
        self.assertEqual(w["waist"], -0.25)

    def test_weights_are_clamped_to_one(self):
        w = morph_weights("male", {**PARAMS, "hips": 0.5, "shoulders": -0.5})
        self.assertEqual((w["hips"], w["shoulders"]), (1.0, -1.0))

    def test_mass_is_split_into_two_one_sided_targets(self):
        heavy = morph_weights("female", {**PARAMS, "bmi": 28.0})
        light = morph_weights("female", {**PARAMS, "bmi": 16.0})
        self.assertGreater(heavy["mass_plus"], 0)
        self.assertEqual(heavy["mass_minus"], 0)
        self.assertGreater(light["mass_minus"], 0)
        self.assertEqual(light["mass_plus"], 0)

    def test_body_type_shifts_the_mass(self):
        endo = morph_weights("male", {**PARAMS, "body_type_bias": 0.08})
        ecto = morph_weights("male", {**PARAMS, "body_type_bias": -0.05})
        self.assertGreater(endo["mass_plus"], 0)
        self.assertGreater(ecto["mass_minus"], 0)


class TemplateFileTests(SimpleTestCase):
    def setUp(self):
        for gender in ("female", "male"):
            if not template_available(gender):
                self.skipTest(f"немає шаблону {template_path(gender)}")

    def test_result_is_a_valid_glb_that_keeps_the_binary_part(self):
        for gender in ("female", "male"):
            glb = build_avatar_glb(gender, PARAMS)
            doc = read_doc(glb)
            self.assertGreaterEqual(len(doc["meshes"]), 5)
            self.assertEqual(len(doc["skins"]), 1)

    def test_body_gets_the_morph_weights_in_target_order(self):
        doc = read_doc(build_avatar_glb("female", {**PARAMS, "waist": -AMPLITUDE["female"]["waist"]}))
        body = mesh_by_node(doc, "_body")
        names = body["extras"]["targetNames"]
        self.assertEqual(len(body["weights"]), len(names))
        weights = dict(zip(names, body["weights"]))
        self.assertEqual(weights["female_170_waist"], -1.0)
        self.assertEqual(sum(1 for v in body["weights"] if v), 1)

    def test_garments_follow_the_body_and_start_in_size_m(self):
        doc = read_doc(build_avatar_glb("male", {**PARAMS, "hips": AMPLITUDE["male"]["hips"]}))
        tee = mesh_by_node(doc, "tee_male")
        w = dict(zip(tee["extras"]["targetNames"], tee["weights"]))
        self.assertEqual(w["tee_male_B_hips"], 1.0)
        self.assertEqual((w["tee_male_XS"], w["tee_male_6XL"]), (0.0, 0.0))

    def test_height_scales_the_armature_only(self):
        base = read_doc(build_avatar_glb("female", {**PARAMS, "height_m": 1.7}))
        tall = read_doc(build_avatar_glb("female", {**PARAMS, "height_m": 1.87}))
        arm = lambda d: next(n for n in d["nodes"] if n.get("name") == "Armature")["scale"]
        for a, b in zip(arm(base), arm(tall)):
            self.assertAlmostEqual(b / a, 1.87 / 1.7, places=3)

    def test_skin_colour_is_written_as_linear_base_colour(self):
        doc = read_doc(build_avatar_glb("female", PARAMS, [255, 128, 0]))
        body = mesh_by_node(doc, "_body")
        factor = doc["materials"][body["primitives"][0]["material"]]["pbrMetallicRoughness"]["baseColorFactor"]
        self.assertEqual(factor[0], 1.0)
        self.assertAlmostEqual(factor[1], 0.2159, places=3)
        self.assertEqual((factor[2], factor[3]), (0.0, 1.0))

    def test_scene_extras_carry_params_and_weights(self):
        doc = read_doc(build_avatar_glb("male", {**PARAMS, "chest": 0.05}))
        extras = doc["scenes"][0]["extras"]
        self.assertEqual(extras["template"], "male")
        self.assertEqual(extras["morph"]["chest"], 0.05)
        self.assertIn("chest", extras["weights"])

    def test_the_template_is_not_modified_between_calls(self):
        a = build_avatar_glb("female", {**PARAMS, "waist": 0.1})
        b = build_avatar_glb("female", PARAMS)
        self.assertNotEqual(a, b)
        self.assertEqual(b, build_avatar_glb("female", PARAMS))


@override_settings(MEDIA_ROOT=_TMP, FILE_ENCRYPTION_KEY=Fernet.generate_key().decode(), AVATAR_GENERATION_EAGER=True)
class GenerationUsesTheTemplateTests(BaseTest):
    @classmethod
    def tearDownClass(cls):
        super().tearDownClass()
        shutil.rmtree(_TMP, ignore_errors=True)

    def setUp(self):
        super().setUp()
        if not (template_available("female") and template_available("male")):
            self.skipTest("немає шаблонів у avatars/assets")

    def make(self, user=None, **over):
        avatar = super().make(user=user, **over)
        photo = AvatarPhoto(avatar=avatar, kind="front", quality={"ok": True})
        photo.file.save("front.jpg", ContentFile(make_photo().read()), save=False)
        photo.save()
        return avatar

    def model(self, avatar):
        resp = self.client.get(reverse("avatar-model", args=[avatar.pk]))
        self.assertEqual(resp.status_code, 200)
        return read_doc(b"".join(resp.streaming_content))

    def test_ready_avatar_is_built_from_the_template(self):
        a = self.make(gender="male", height_cm=187, weight_kg=95)
        self.assertEqual(self.client.post(reverse("avatar-generate", args=[a.pk])).status_code, 202)
        doc = self.model(a)
        extras = doc["scenes"][0]["extras"]
        self.assertEqual(extras["template"], "male")
        self.assertAlmostEqual(extras["height_scale"], 1.87 / 1.8, places=2)
        self.assertGreater(extras["weights"]["mass_plus"], 0)

    def test_gender_selects_the_template(self):
        a = self.make(gender="female", height_cm=170)
        self.client.post(reverse("avatar-generate", args=[a.pk]))
        self.assertEqual(self.model(a)["scenes"][0]["extras"]["template"], "female")

    @override_settings(AVATAR_TEMPLATE_DIR=_TMP + "/none")
    def test_without_a_template_the_placeholder_box_is_used(self):
        a = self.make(gender="male", height_cm=180)
        self.assertEqual(self.client.post(reverse("avatar-generate", args=[a.pk])).status_code, 202)
        doc = self.model(a)
        self.assertNotIn("skins", doc)
        self.assertAlmostEqual(doc["accessors"][0]["max"][1], 1.8, places=2)
