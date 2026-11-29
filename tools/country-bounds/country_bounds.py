"""Emprise du territoire principal de chaque pays, pour app/.../map/CountryBounds.kt.

Source : Natural Earth, ne_50m_admin_0_countries (domaine public), au format GeoJSON :
    curl -sSfL -o countries.geojson \
      https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/ne_50m_admin_0_countries.geojson
    python3 -I tools/country-bounds/country_bounds.py countries.geojson > rows.txt

Les lignes produites remplacent le contenu de la table BOUNDS de CountryBounds.kt.

Methode : le plus grand polygone du pays, puis, de proche en proche, les polygones dont le centre tombe dans
l'emprise retenue elargie de 30 % (+2 degres). La Corse rejoint la France, la Guyane non : l'emprise sert a
recadrer la carte, et une emprise qui couvre la moitie du globe ne montrerait rien. Arrondi au dixieme vers
l'exterieur, pour qu'une ile minuscule garde une emprise non vide.
"""
import json
import math
import sys

RELATIVE_MARGIN = 0.3
ABSOLUTE_MARGIN_DEGREES = 2.0


def ring_area(ring):
    """Aire (en degres carres) d'un anneau, par la formule du lacet : seul l'ordre des tailles compte."""
    total = 0.0
    for (x1, y1), (x2, y2) in zip(ring, ring[1:] + ring[:1]):
        total += x1 * y2 - x2 * y1
    return abs(total) / 2


def ring_bbox(ring):
    xs = [point[0] for point in ring]
    ys = [point[1] for point in ring]
    return [min(xs), min(ys), max(xs), max(ys)]


def main_territory_bbox(polygons):
    """L'emprise du territoire principal : le plus grand polygone et ceux qui le jouxtent, de proche en proche.

    Renvoie (aire du plus grand polygone, [ouest, sud, est, nord])."""
    parts = sorted(((ring_area(polygon[0]), ring_bbox(polygon[0])) for polygon in polygons), key=lambda item: -item[0])
    kept = list(parts[0][1])
    remaining = [bbox for _, bbox in parts[1:]]
    changed = True
    while changed:
        changed = False
        margin_x = (kept[2] - kept[0]) * RELATIVE_MARGIN + ABSOLUTE_MARGIN_DEGREES
        margin_y = (kept[3] - kept[1]) * RELATIVE_MARGIN + ABSOLUTE_MARGIN_DEGREES
        for bbox in list(remaining):
            center_x, center_y = (bbox[0] + bbox[2]) / 2, (bbox[1] + bbox[3]) / 2
            if kept[0] - margin_x <= center_x <= kept[2] + margin_x and kept[1] - margin_y <= center_y <= kept[3] + margin_y:
                kept = [min(kept[0], bbox[0]), min(kept[1], bbox[1]), max(kept[2], bbox[2]), max(kept[3], bbox[3])]
                remaining.remove(bbox)
                changed = True
    return parts[0][0], kept


def round_outward(bbox):
    west, south, east, north = bbox
    return [math.floor(west * 10) / 10, math.floor(south * 10) / 10, math.ceil(east * 10) / 10, math.ceil(north * 10) / 10]


def country_bounds(geojson):
    """{code ISO alpha-2 en minuscules: [ouest, sud, est, nord]} pour chaque pays qui a un code."""
    rows = {}
    for feature in geojson["features"]:
        properties = feature["properties"]
        # ISO_A2_EH d'abord : ISO_A2 vaut -99 pour la France et la Norvege dans Natural Earth.
        code = properties.get("ISO_A2_EH") or properties.get("ISO_A2")
        if not code or code == "-99" or len(code) != 2:
            continue
        geometry = feature["geometry"]
        polygons = geometry["coordinates"] if geometry["type"] == "MultiPolygon" else [geometry["coordinates"]]
        area, bbox = main_territory_bbox(polygons)
        code = code.lower()
        # Deux entites pour un meme code : la plus grande l'emporte.
        if code in rows and rows[code][0] >= area:
            continue
        rows[code] = (area, bbox)
    return {code: round_outward(bbox) for code, (_, bbox) in rows.items()}


def kotlin_rows(bounds):
    return "\n".join(
        f'        "{code}" to Bbox({west:.1f}, {south:.1f}, {east:.1f}, {north:.1f}),'
        for code, (west, south, east, north) in sorted(bounds.items())
    )


if __name__ == "__main__":
    with open(sys.argv[1]) as source:
        result = country_bounds(json.load(source))
    print(len(result), file=sys.stderr)
    print(kotlin_rows(result))
