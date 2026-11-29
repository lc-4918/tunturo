"""Tests de country_bounds.py : python3 -m unittest test_country_bounds (sans reseau)."""
import unittest

import country_bounds


def square(west, south, size):
    return [[[west, south], [west + size, south], [west + size, south + size], [west, south + size], [west, south]]]


def feature(code, polygons, field="ISO_A2_EH"):
    return {"properties": {field: code}, "geometry": {"type": "MultiPolygon", "coordinates": polygons}}


class CountryBoundsTest(unittest.TestCase):

    def test_une_ile_proche_rejoint_le_territoire_une_lointaine_non(self):
        mainland = square(0, 40, 10)
        near_island = square(11, 41, 1)
        far_territory = square(-55, 3, 2)
        bounds = country_bounds.country_bounds({"features": [feature("FR", [mainland, near_island, far_territory])]})
        self.assertEqual(bounds["fr"], [0.0, 40.0, 12.0, 50.0])

    def test_les_codes_sans_valeur_sont_ignores(self):
        geojson = {"features": [feature("-99", [square(0, 0, 1)]), feature("", [square(0, 0, 1)], field="ISO_A2")]}
        self.assertEqual(country_bounds.country_bounds(geojson), {})

    def test_l_arrondi_se_fait_vers_l_exterieur(self):
        self.assertEqual(country_bounds.round_outward([-62.88, 17.87, -62.79, 17.97]), [-62.9, 17.8, -62.7, 18.0])

    def test_la_ligne_kotlin(self):
        self.assertEqual(country_bounds.kotlin_rows({"ad": [1.4, 42.4, 1.8, 42.7]}),
                         '        "ad" to Bbox(1.4, 42.4, 1.8, 42.7),')


if __name__ == "__main__":
    unittest.main()
