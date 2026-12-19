import math

from django.test import SimpleTestCase
from django.urls import reverse

from catalog.models import Product, ProductSize
from catalog.tests import CatalogBase

from .engine import evaluate_size, radial_ease_cm
from .morph import garment_key, morph_weights


class RadialEaseTests(SimpleTestCase):
    def test_regular_fit_adds_six_cm_of_circumference(self):
        self.assertEqual(radial_ease_cm(94, 94, "regular"), round(6 / (2 * math.pi), 2))

    def test_slim_is_tighter_and_loose_is_looser(self):
        slim, regular, loose = (radial_ease_cm(94, 94, f) for f in ("slim", "regular", "loose"))
        self.assertLess(slim, regular)
        self.assertLess(regular, loose)

    def test_a_body_bigger_than_the_garment_gives_zero_not_negative(self):
        self.assertEqual(radial_ease_cm(120, 94, "regular"), 0.0)

    def test_unknown_fit_type_falls_back_to_regular(self):
        self.assertEqual(radial_ease_cm(94, 94, "weird"), radial_ease_cm(94, 94, "regular"))


class ZoneEaseTests(SimpleTestCase):
    def size(self, fit_type="regular"):
        p = Product(fit_type=fit_type)
        return ProductSize(product=p, label="M", chest_min=92, chest_max=100, waist_min=78, waist_max=86,
                           shoulders_min=44, shoulders_max=48)

    def test_circular_zones_get_ease_and_linear_zones_do_not(self):
        m = {"chest_circumference": 96, "waist_circumference": 82, "shoulder_width": 46}
        zones = {z["zone"]: z for z in evaluate_size(self.size(), m, 0.03)["zones"]}
        self.assertIn("ease_cm", zones["chest"])
        self.assertIn("ease_cm", zones["waist"])
        self.assertNotIn("ease_cm", zones["shoulders"])

    def test_fit_type_of_the_product_changes_the_ease(self):
        m = {"chest_circumference": 96}
        slim = evaluate_size(self.size("slim"), m, 0.03)["zones"][0]["ease_cm"]
        loose = evaluate_size(self.size("loose"), m, 0.03)["zones"][0]["ease_cm"]
        self.assertGreater(loose, slim)

    def test_size_without_a_product_still_works(self):
        size = ProductSize(label="M", chest_min=92, chest_max=100)
        zone = evaluate_size(size, {"chest_circumference": 96}, 0.03)["zones"][0]
        self.assertEqual(zone["ease_cm"], radial_ease_cm(96, 100, "regular"))


class MorphWeightsTests(SimpleTestCase):
    def zones(self, ease, zone="chest"):
        return [{"zone": zone, "status": "perfect", "ease_cm": ease}]

    def test_base_ease_means_zero_weights(self):
        w = morph_weights("tshirts", "female", self.zones(1.2))
        self.assertEqual(w["targets"], {"XS": 0.0, "6XL": 0.0})

    def test_more_room_drives_the_big_target_only(self):
        w = morph_weights("tshirts", "female", self.zones(4.0))
        self.assertGreater(w["targets"]["6XL"], 0)
        self.assertEqual(w["targets"]["XS"], 0.0)

    def test_less_room_drives_the_xs_target_only(self):
        w = morph_weights("hoodies", "male", self.zones(0.5))
        self.assertGreater(w["targets"]["XS"], 0)
        self.assertEqual(w["targets"]["6XL"], 0.0)

    def test_weights_are_clamped_to_one(self):
        self.assertEqual(morph_weights("tshirts", "male", self.zones(99))["targets"]["6XL"], 1.0)
        self.assertEqual(morph_weights("tshirts", "male", self.zones(0.0))["targets"]["XS"], 1.0)

    def test_jeans_are_driven_by_the_hips(self):
        self.assertIsNone(morph_weights("jeans", "male", self.zones(2.0, "chest")))
        self.assertIsNotNone(morph_weights("jeans", "male", self.zones(2.0, "hips")))

    def test_dress_has_only_a_female_template(self):
        self.assertEqual(garment_key("dresses", "male"), "dress_female")

    def test_unknown_category_has_no_morph(self):
        self.assertIsNone(morph_weights("socks", "male", self.zones(2.0)))


class EvaluateReturnsMorphTests(CatalogBase):
    def test_the_evaluate_response_carries_the_morph_weights(self):
        self.make_avatar()
        product = self.make_product()
        r = self.client.post(reverse("fit-evaluate"), {"product_id": product.pk}, format="json")
        self.assertEqual(r.status_code, 200, r.data)
        self.assertEqual(r.data["morph"]["garment"], "tee_male")
        self.assertEqual(set(r.data["morph"]["targets"]), {"XS", "6XL"})
        self.assertTrue(all("ease_cm" in z for z in r.data["result"]["zones"] if z["zone"] in ("chest", "waist", "hips")))
