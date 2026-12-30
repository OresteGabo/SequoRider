# Offline Lomé pilot map data

The Rider pack uses the public Togo OpenStreetMap snapshot from Geofabrik. The extract reports data through **2026-12-27 21:21:36 UTC**. The map covers the rectangle from **1.168° E, 6.105° N** to **1.278° E, 6.205° N**. It contains 8,174 lines, 300 polygons, 29,117 routing nodes and 64,743 directed edges. The JSON is 2.73 MB before compression. The underlying data is **© OpenStreetMap contributors**, licensed under ODbL 1.0. [Geofabrik Togo downloads](https://download.geofabrik.de/africa/togo.html) · [OpenStreetMap copyright and attribution](https://www.openstreetmap.org/copyright)

## Try the pilot

Open **Offline route pilot** from sign-in or the Home menu. The bundled public junctions give an offline preview. Choose **Change** on either pin to confirm coordinates you verified, including a precise GPS position at your current stop when available.

Turn off Wi-Fi and mobile data on the test device. Open the map, start GPS, grant precise location while using the app, and select **To pickup** or **To drop-off**. Check that the route advances near the chosen road, that noisy or out-of-coverage positions pause guidance, and that leaving the screen stops GPS. A device in Lomé is needed to validate road access, actual pickup entrances, and live GPS performance.

The pilot keeps its pins and GPS fixes in the current screen session. It displays route geometry and remaining distance. Pilot routing is independent of order state and checkout pricing.

## Rebuild

Run from the Rider repository with Python 3.9 or newer. Keep the 60 MB source extract outside the repository. The exporter checks the pinned source SHA‑256 before parsing and writes deterministic output. `--source` records the authoritative URL when deliberately using a newer snapshot. `--list-anchors` lists named public junctions present in the routing graph before changing the curated anchors.

```sh
curl -fL https://download.geofabrik.de/africa/togo-261227.osm.pbf \
  -o /tmp/togo-261227.osm.pbf
python3 scripts/build-lome-scooter-pilot.py /tmp/togo-261227.osm.pbf
```

The exporter decodes Geofabrik’s public OSM PBF with the Python standard library. The bundle records the input SHA‑256 and the map timestamp. [OSM PBF format](https://wiki.openstreetmap.org/wiki/PBF_Format)

## Public pilot junctions

| Junction | Longitude, latitude | OSM node |
| --- | --- | --- |
| Avenue de la Libération / Rue du Commerce | 1.225893, 6.124176 | [687078384](https://www.openstreetmap.org/node/687078384) |
| Boulevard du 13 Janvier / Rue de l’Entente | 1.237531, 6.129500 | [748835611](https://www.openstreetmap.org/node/748835611) |

Each marker uses the coordinate of the named shared road node rounded to six decimal places. Both connect to permitted public roads in the exported graph. The generator verifies a directed path in each direction and reports **1,487 m** each way on this snapshot. These public junction markers are independent of any rider or customer account.

## Routing coverage

The graph uses road segments from the snapshot with both endpoints inside the pilot bounds. It applies ordinary and reversed one-way directions, roundabouts, explicit scooter and general motor-vehicle access, and mapped barriers. Basic `no_*` relations forbid matching incoming and outgoing edge pairs. Basic `only_*` relations forbid every other outgoing edge. Conditional access or ambiguous directions close the affected segment. Conditional or ambiguous mapped turns close their affected node, and unsupported via-way restrictions close their relevant via ways. This snapshot closed four via-way restrictions and produced zero applicable node restriction pairs. [OSM access tags](https://wiki.openstreetmap.org/wiki/Key:access) · [OSM turn restriction relations](https://wiki.openstreetmap.org/wiki/Relation:restriction)

The base map draws roads, waterways and fully contained simple water and green polygons. Graph coverage and availability depend on current OSM tagging and the pilot boundary. The renderer uses simple polygons. Routing distances describe the recorded road geometry at the snapshot date. Local signs, temporary road changes, and traffic require field verification.
