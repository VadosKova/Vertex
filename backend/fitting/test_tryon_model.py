import shutil
import tempfile

from cryptography.fernet import Fernet
from django.core.files.base import ContentFile
from django.test import override_settings
from django.urls import reverse

from avatars.models import Avatar
from avatars.services.template import build_avatar_glb, template_available
from avatars.services.tryon import _split, reachable_names
from catalog.tests import CatalogBase

_TMP = tempfile.mkdtemp()
PARAMS = {"chest": 0.0, "waist": 0.0, "hips": 0.0, "shoulders": 0.0, "bmi": 22.0, "body_type_bias": 0.0, "height_m": 1.8}


@override_settings(MEDIA_ROOT=_TMP, FILE_ENCRYPTION_KEY=Fernet.generate_key().decode())
class SessionModelTests(CatalogBase):
    @classmethod
    def tearDownClass(cls):
        super().tearDownClass()
        shutil.rmtree(_TMP, ignore_errors=True)

    def setUp(self):
        super().setUp()
        if not template_available("male"):
            self.skipTest("немає шаблону avatars/assets/male.glb")
        self.avatar = self.make_avatar()
        self.avatar.model_file.save("a.glb", ContentFile(build_avatar_glb("male", PARAMS)), save=False)
        self.avatar.status = Avatar.Status.READY
        self.avatar.save()
        self.sid = self.client.post(reverse("sessions"), {}, format="json").data["id"]

    def add(self, product, size=None, **extra):
        body = {"product_id": product.pk, **({"size": size} if size else {}), **extra}
        return self.client.post(reverse("session-items", args=[self.sid]), body, format="json")

    def model(self, heatmap=False):
        resp = self.client.get(reverse("session-model", args=[self.sid]) + ("?heatmap=1" if heatmap else ""))
        self.assertEqual(resp.status_code, 200, getattr(resp, "data", None))
        self.assertEqual(resp["Content-Type"], "model/gltf-binary")
        doc, binary = _split(resp.content)
        return doc, reachable_names(doc)

    def test_empty_session_has_no_garments(self):
        _, names = self.model()
        self.assertNotIn("tee_male", names)
        self.assertIn("HairCap", names)

    def test_added_product_shows_up_as_its_garment(self):
        self.assertEqual(self.add(self.make_product()).status_code, 201)
        _, names = self.model()
        self.assertIn("tee_male", names)
        self.assertNotIn("hoodie_male", names)

    def test_hidden_item_is_left_out(self):
        item_id = self.add(self.make_product()).data["items"][0]["id"]
        self.assertIn("tee_male", self.model()[1])
        resp = self.client.patch(reverse("session-item", args=[self.sid, item_id]), {"visible": False}, format="json")
        self.assertEqual(resp.status_code, 200, resp.data)
        self.assertNotIn("tee_male", self.model()[1])

    def test_heatmap_flag_controls_the_colour_attribute(self):
        self.add(self.make_product())
        doc, _ = self.model(heatmap=False)
        self.assertNotIn("COLOR_0", str(doc["meshes"]))
        doc, _ = self.model(heatmap=True)
        self.assertIn("COLOR_0", str(doc["meshes"]))
        self.assertTrue(doc["scenes"][0]["extras"]["tryon"]["heatmap"])

    def test_size_weights_follow_the_evaluated_fit(self):
        product = self.make_product()
        label = list(product.sizes.order_by("order").values_list("label", flat=True))[0]
        expected = self.client.post(reverse("fit-evaluate"), {"product_id": product.pk, "size": label}, format="json").data["morph"]["targets"]
        self.add(product, size=label)
        doc, _ = self.model()
        tee = next(m for m in doc["meshes"] if (m.get("extras") or {}).get("targetNames", [""])[0].startswith("tee_male"))
        w = dict(zip(tee["extras"]["targetNames"], tee["weights"]))
        self.assertEqual((w["tee_male_XS"], w["tee_male_6XL"]), (expected["XS"], expected["6XL"]))

    def test_other_users_session_is_not_available(self):
        self.client.force_authenticate(self.other)
        self.assertEqual(self.client.get(reverse("session-model", args=[self.sid])).status_code, 404)

    def test_avatar_without_a_ready_model_gives_404(self):
        Avatar.objects.filter(pk=self.avatar.pk).update(status=Avatar.Status.DRAFT)
        self.assertEqual(self.client.get(reverse("session-model", args=[self.sid])).status_code, 404)
