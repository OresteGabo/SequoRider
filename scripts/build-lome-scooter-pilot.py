#!/usr/bin/env python3
"""Build the bounded Lomé offline pilot from a public Geofabrik OSM PBF."""

from __future__ import annotations

import argparse
from collections import Counter, defaultdict
from datetime import datetime, timezone
from hashlib import sha256
from heapq import heappop, heappush
import json
from math import asin, cos, radians, sin, sqrt
from pathlib import Path
import struct
import zlib


SOURCE = 'https://download.geofabrik.de/africa/togo-261227.osm.pbf'
SOURCE_SHA256 = '61103ec2244f7d0006a0084c1aa77d886d3faa8c85a533e12f07f0421cadf622'
BOUNDS = (1.168, 6.105, 1.278, 6.205)  # west, south, east, north
CENTER = (1.223, 6.145)
CLASSES = ('major', 'arterial', 'secondary', 'local', 'service', 'path', 'water', 'green')
DEFAULT_OUTPUT = Path(__file__).resolve().parents[1] / 'shared/src/commonMain/composeResources/files/lome_scooter_pilot.json'
PILOT_ANCHORS = (
    ('commerce-junction', 687078384, ('Avenue de la Libération', 'Rue du Commerce')),
    ('entente-junction', 748835611, ('Boulevard du 13 Janvier', "Rue de l'Entente")),
)

ROAD_CLASSES = {
    'motorway': 'major', 'motorway_link': 'major', 'trunk': 'major', 'trunk_link': 'major',
    'primary': 'arterial', 'primary_link': 'arterial',
    'secondary': 'secondary', 'secondary_link': 'secondary', 'tertiary': 'secondary', 'tertiary_link': 'secondary',
    'residential': 'local', 'unclassified': 'local', 'living_street': 'local', 'road': 'local',
    'service': 'service', 'track': 'service',
    'footway': 'path', 'pedestrian': 'path', 'path': 'path', 'cycleway': 'path', 'steps': 'path',
}
ROUTABLE = {
    'trunk', 'trunk_link', 'primary', 'primary_link', 'secondary', 'secondary_link',
    'tertiary', 'tertiary_link', 'unclassified', 'residential', 'living_street', 'service',
}
ACCESS_KEYS = ('moped', 'motorcycle', 'motor_vehicle', 'vehicle', 'access')
ONEWAY_KEYS = ('oneway:moped', 'oneway:motorcycle', 'oneway:motor_vehicle', 'oneway:vehicle', 'oneway')
ALLOWED = {'yes', 'permissive', 'designated', 'official'}
OPEN_BARRIERS = {'no', 'entrance', 'cattle_grid', 'toll_booth', 'border_control', 'kerb'}


def varints(data):
    value = shift = 0
    for byte in data:
        value |= (byte & 127) << shift
        if byte & 128:
            shift += 7
            if shift >= 70:
                raise ValueError('Invalid PBF varint')
        else:
            yield value
            value = shift = 0
    if shift:
        raise ValueError('Truncated PBF varint')


def read_varint(data, position):
    value = shift = 0
    while position < len(data):
        byte = data[position]
        position += 1
        value |= (byte & 127) << shift
        if byte < 128:
            return value, position
        shift += 7
        if shift >= 70:
            break
    raise ValueError('Invalid PBF varint')


def fields(data):
    """Only protobuf wire types used by the public OSM PBF format."""
    result = defaultdict(list)
    position = 0
    while position < len(data):
        tag, position = read_varint(data, position)
        wire = tag & 7
        if wire == 0:
            value, position = read_varint(data, position)
        elif wire == 2:
            length, position = read_varint(data, position)
            end = position + length
            if end > len(data):
                raise ValueError('Truncated PBF field')
            value, position = data[position:end], end
        elif wire in (1, 5):
            length = 8 if wire == 1 else 4
            value, position = data[position:position + length], position + length
            if len(value) != length:
                raise ValueError('Truncated PBF field')
        else:
            raise ValueError(f'Unsupported protobuf wire type {wire}')
        result[tag >> 3].append(value)
    return result


def first(message, field, default=None):
    values = message.get(field)
    return values[0] if values else default


def packed(message, field):
    for value in message.get(field, ()):
        if isinstance(value, int):
            yield value
        else:
            yield from varints(value)


def zigzag(value):
    return (value >> 1) ^ -(value & 1)


def signed64(value):
    return value - (1 << 64) if value >= (1 << 63) else value


def deltas(values):
    total = 0
    for value in values:
        total += zigzag(value)
        yield total


def pbf_blobs(path):
    with path.open('rb') as stream:
        while size_bytes := stream.read(4):
            if len(size_bytes) != 4:
                raise ValueError('Truncated PBF blob header')
            header_size = struct.unpack('>I', size_bytes)[0]
            if not 0 < header_size <= 64 * 1024:
                raise ValueError('Invalid PBF blob header size')
            header = fields(stream.read(header_size))
            size = first(header, 3, 0)
            if not 0 < size <= 32 * 1024 * 1024:
                raise ValueError('Invalid PBF blob size')
            body = stream.read(size)
            if len(body) != size:
                raise ValueError('Truncated PBF blob')
            block = fields(body)
            raw = first(block, 1)
            if raw is None:
                encoded = first(block, 3)
                decoded_size = first(block, 2, 0)
                if encoded is None or not 0 < decoded_size <= 32 * 1024 * 1024:
                    raise ValueError('Expected raw or zlib-compressed OSM PBF blocks')
                decoder = zlib.decompressobj()
                raw = decoder.decompress(encoded, decoded_size + 1)
                if len(raw) != decoded_size or not decoder.eof:
                    raise ValueError('OSM PBF block size mismatch')
            yield first(header, 1), fields(raw)


def in_bounds(point):
    west, south, east, north = BOUNDS
    lon, lat = point
    return west <= lon <= east and south <= lat <= north


def tag_map(message, strings):
    return {strings[key]: strings[value] for key, value in zip(packed(message, 2), packed(message, 3))}


def dense_tags(values, strings, keep):
    tags = {}
    for key in values:
        if key == 0:
            break
        value = next(values)
        if keep:
            tags[strings[key]] = strings[value]
    return tags


def relevant_conditional(tags, keys):
    return any(key + suffix in tags for key in keys for suffix in (':conditional', ':forward:conditional', ':backward:conditional'))


def first_access(tags, suffix=''):
    return next((tags[key + suffix] for key in ACCESS_KEYS if key + suffix in tags), None)


def node_blocks_scooter(tags):
    if relevant_conditional(tags, ACCESS_KEYS):
        return True
    access = first_access(tags)
    if access is not None and access not in ALLOWED:
        return True
    barrier = tags.get('barrier', 'no')
    if barrier in OPEN_BARRIERS:
        return False
    return not any(tags.get(key) in ALLOWED for key in ('moped', 'motorcycle'))


def read_extract(path):
    nodes = {}
    barriers = set()
    ways = {}
    restrictions = []
    timestamp = None

    def add_node(node_id, point, tags):
        nodes[node_id] = (round(point[0], 6), round(point[1], 6))
        if node_blocks_scooter(tags):
            barriers.add(node_id)

    for block_type, block in pbf_blobs(path):
        if block_type == b'OSMHeader':
            timestamp = first(block, 32)
            features = set(block.get(4, ()))
            if not features.issubset({b'OsmSchema-V0.6', b'DenseNodes'}):
                raise ValueError('Unsupported required feature in the OSM PBF extract')
            continue
        if block_type != b'OSMData':
            continue
        string_table = fields(first(block, 1, b'')).get(1, ())
        strings = [item.decode('utf-8') for item in string_table]
        granularity = first(block, 17, 100)
        lat_offset = signed64(first(block, 19, 0))
        lon_offset = signed64(first(block, 20, 0))
        for raw_group in block.get(2, ()):
            group = fields(raw_group)
            for raw in group.get(1, ()):
                node = fields(raw)
                point = ((lon_offset + granularity * zigzag(first(node, 9))) * 1e-9,
                         (lat_offset + granularity * zigzag(first(node, 8))) * 1e-9)
                if in_bounds(point):
                    add_node(zigzag(first(node, 1)), point, tag_map(node, strings))
            for raw in group.get(2, ()):
                dense = fields(raw)
                tags = packed(dense, 10)
                for node_id, lat, lon in zip(deltas(packed(dense, 1)), deltas(packed(dense, 8)), deltas(packed(dense, 9))):
                    point = ((lon_offset + granularity * lon) * 1e-9, (lat_offset + granularity * lat) * 1e-9)
                    keep = in_bounds(point)
                    node_tags = dense_tags(tags, strings, keep)
                    if keep:
                        add_node(node_id, point, node_tags)
            for raw in group.get(3, ()):
                way = fields(raw)
                tags = tag_map(way, strings)
                if not map_class(tags):
                    continue
                refs = tuple(deltas(packed(way, 8)))
                if any(node_id in nodes for node_id in refs):
                    ways[first(way, 1)] = (refs, tags)
            for raw in group.get(4, ()):
                relation = fields(raw)
                tags = tag_map(relation, strings)
                if not tags.get('type', '').startswith('restriction'):
                    continue
                members = tuple((strings[role], member, kind) for role, member, kind in zip(
                    packed(relation, 8), deltas(packed(relation, 9)), packed(relation, 10),
                ))
                if any((kind == 0 and member in nodes) or (kind == 1 and member in ways) for _, member, kind in members):
                    restrictions.append((tags, members))
    if not timestamp or not nodes or not ways:
        raise ValueError('Extract has no replication timestamp or no map coverage in the Lomé pilot')
    return nodes, barriers, ways, restrictions, timestamp


def map_class(tags):
    road = ROAD_CLASSES.get(tags.get('highway'))
    if road:
        return road, False
    if tags.get('natural') == 'water' or tags.get('waterway') == 'riverbank':
        return 'water', True
    if tags.get('waterway') in {'river', 'stream', 'canal', 'drain'}:
        return 'water', False
    if (tags.get('leisure') in {'park', 'garden', 'recreation_ground'}
            or tags.get('landuse') in {'grass', 'forest', 'recreation_ground'} or tags.get('natural') == 'wood'):
        return 'green', True
    return None


def make_map(ways, nodes):
    roads, areas = [], []
    for refs, tags in ways.values():
        classification, area = map_class(tags)
        class_index = CLASSES.index(classification)
        if area:
            if len(refs) >= 4 and refs[0] == refs[-1] and all(ref in nodes for ref in refs):
                areas.append([class_index, [nodes[ref] for ref in refs]])
            continue
        line = []
        for ref in refs:
            if ref in nodes:
                point = nodes[ref]
                if not line or line[-1] != point:
                    line.append(point)
            else:
                if len(line) > 1:
                    roads.append([class_index, line])
                line = []
        if len(line) > 1:
            roads.append([class_index, line])
    return {'roadClasses': CLASSES, 'roads': roads, 'areas': areas}


def direction(tags, stats):
    if tags.get('highway') not in ROUTABLE | {'track'}:
        return None
    if relevant_conditional(tags, ACCESS_KEYS + ONEWAY_KEYS):
        stats['excludedConditionalWays'] += 1
        return None
    access = first_access(tags)
    if access is not None and access not in ALLOWED:
        stats['excludedAccessWays'] += 1
        return None
    highway = tags.get('highway')
    if highway not in ROUTABLE and not (highway == 'track' and access in ALLOWED):
        return None
    if tags.get('service') in {'driveway', 'drive-through', 'emergency_access', 'parking_aisle'} and access not in ALLOWED:
        stats['excludedAccessWays'] += 1
        return None
    oneway = next((tags[key] for key in ONEWAY_KEYS if key in tags), None)
    if oneway is None and tags.get('junction') == 'roundabout':
        oneway = 'yes'
    if oneway in {'yes', '1', 'true'}:
        forward, backward = True, False
    elif oneway in {'-1', 'reverse'}:
        stats['reverseOneWayWays'] += 1
        forward, backward = False, True
    elif oneway is None or oneway in {'no', '0', 'false'}:
        forward = backward = True
    else:
        stats['excludedUnresolvedDirectionWays'] += 1
        return None
    if tags.get('junction') == 'roundabout':
        stats['roundaboutWays'] += 1
    return (forward and first_access(tags, ':forward') in ALLOWED | {None},
            backward and first_access(tags, ':backward') in ALLOWED | {None})


def restriction_rule(tags):
    keys = ('restriction:moped', 'restriction:motorcycle', 'restriction:motor_vehicle', 'restriction:vehicle')
    if any(key + ':conditional' in tags for key in keys):
        return None, True
    for key in keys:
        if key in tags:
            return tags[key], False
    exceptions = {mode.strip() for mode in tags.get('except', '').split(';')}
    if exceptions & {'moped', 'motorcycle', 'motor_vehicle', 'vehicle'}:
        return None, False
    return tags.get('restriction'), 'restriction:conditional' in tags


def classify_restrictions(relations, ways, nodes, stats, eligible_way_ids):
    banned_ways, banned_nodes, basic = set(), set(), []
    for tags, members in relations:
        rule, conditional = restriction_rule(tags)
        if rule is None and not conditional:
            continue
        from_ways = {ref for role, ref, kind in members if role == 'from' and kind == 1}
        to_ways = {ref for role, ref, kind in members if role == 'to' and kind == 1}
        via_ways = {ref for role, ref, kind in members if role == 'via' and kind == 1 and ref in ways}
        via_nodes = {ref for role, ref, kind in members if role == 'via' and kind == 0 and ref in nodes}
        if not (from_ways & eligible_way_ids and to_ways & eligible_way_ids):
            # only_* can still block a turn when its permitted exit was excluded from the pilot.
            if not ((conditional or rule and rule.startswith('only_')) and from_ways & eligible_way_ids):
                continue
        if via_ways:
            banned_ways.update(via_ways)
            stats['closedViaWayRestrictions'] += 1
        elif conditional and via_nodes:
            banned_nodes.update(via_nodes)
            stats['closedConditionalTurnRestrictions'] += 1
        elif len(via_nodes) == 1 and via_nodes and rule.startswith(('no_', 'only_')):
            via = next(iter(via_nodes))
            if rule.startswith('only_') and rule != 'only_u_turn' and any(
                via not in (ways[way][0][0], ways[way][0][-1]) for way in to_ways & eligible_way_ids
            ):
                banned_nodes.add(via)
                stats['closedAmbiguousTurnRestrictions'] += 1
            else:
                basic.append((rule, via, from_ways, to_ways))
        elif via_nodes:
            banned_nodes.update(via_nodes)
            stats['closedAmbiguousTurnRestrictions'] += 1
    return banned_ways, banned_nodes, basic


def distance_meters(a, b):
    lon_a, lat_a = map(radians, a)
    lon_b, lat_b = map(radians, b)
    term = sin((lat_b - lat_a) / 2) ** 2 + cos(lat_a) * cos(lat_b) * sin((lon_b - lon_a) / 2) ** 2
    return max(1, round(12_742_017.6 * asin(min(1, sqrt(term)))))


def make_graph(ways, nodes, barriers, relations):
    stats = Counter()
    directions = {way: permitted for way, (_, tags) in ways.items()
                  if (permitted := direction(tags, stats)) is not None and any(permitted)}
    closed_ways, closed_nodes, basic = classify_restrictions(relations, ways, nodes, stats, directions.keys())
    blocked_nodes = barriers | closed_nodes
    raw_edges = []
    incoming, outgoing = defaultdict(list), defaultdict(list)

    def add_edge(start, end, way, meters):
        index = len(raw_edges)
        raw_edges.append((start, end, way, meters))
        incoming[end].append(index)
        outgoing[start].append(index)

    for way, (forward, backward) in directions.items():
        if way in closed_ways:
            continue
        refs = ways[way][0]
        for a, b in zip(refs, refs[1:]):
            if a == b or a not in nodes or b not in nodes:
                continue
            if a in blocked_nodes or b in blocked_nodes:
                stats['blockedIncidentSegments'] += 1
                continue
            meters = distance_meters(nodes[a], nodes[b])
            if forward:
                add_edge(a, b, way, meters)
            if backward:
                add_edge(b, a, way, meters)
    if not raw_edges:
        raise ValueError('No scooter routing edges in the selected area')
    restricted_turns = set()
    for rule, via, from_ways, to_ways in basic:
        changed = False
        for entering in incoming[via]:
            origin, _, from_way, _ = raw_edges[entering]
            if from_way not in from_ways:
                continue
            for exiting in outgoing[via]:
                _, destination, to_way, _ = raw_edges[exiting]
                matches = to_way in to_ways and (not rule.endswith('u_turn') or destination == origin)
                if matches != rule.startswith('only_'):
                    restricted_turns.add((entering, exiting))
                    changed = True
        if changed:
            stats['appliedNodeTurnRestrictions'] += 1
    graph_nodes = {node for a, b, _, _ in raw_edges for node in (a, b)}
    node_indices = {node: index for index, node in enumerate(sorted(graph_nodes))}
    graph = {
        'nodes': [nodes[node] for node in node_indices],
        'edges': [(node_indices[a], node_indices[b], meters) for a, b, _, meters in raw_edges],
        'restrictedTurns': sorted(restricted_turns),
    }
    stats['mappedBarrierNodes'] = len(barriers)
    return graph, stats, node_indices, raw_edges


def public_junctions(raw_edges, ways, nodes):
    street_names = defaultdict(set)
    for first_node, second_node, way_id, _ in raw_edges:
        tags = ways[way_id][1]
        name = tags.get('name', '').strip()
        if name and tags.get('highway') not in {'service', 'track'}:
            street_names[first_node].add(name)
            street_names[second_node].add(name)
    return {node: sorted(names) for node, names in street_names.items() if len(names) >= 2 and in_bounds(nodes[node])}


def path_distance(graph, start, end):
    adjacency = defaultdict(list)
    for edge_index, (a, _, _) in enumerate(graph['edges']):
        adjacency[a].append(edge_index)
    forbidden = set(graph['restrictedTurns'])
    queue = [(0, start, -1)]
    best = {-1: 0}
    while queue:
        meters, node, entering = heappop(queue)
        if meters != best[entering]:
            continue
        if node == end:
            return meters
        for edge_index in adjacency[node]:
            if (entering, edge_index) in forbidden:
                continue
            _, next_node, length = graph['edges'][edge_index]
            cost = meters + length
            if cost < best.get(edge_index, float('inf')):
                best[edge_index] = cost
                heappush(queue, (cost, next_node, edge_index))
    return None


def curated_anchors(junctions, graph, node_indices, raw_edges, ways):
    pins = []
    connected = defaultdict(set)
    for a, b, way, _ in raw_edges:
        connected[a].add(way)
        connected[b].add(way)
    if len(PILOT_ANCHORS) != 2:
        raise ValueError('Choose two exact pilot junctions with --list-anchors before building the bundle')
    for pin_id, osm_node, names in PILOT_ANCHORS:
        if not set(names).issubset(junctions.get(osm_node, ())):
            raise ValueError(f'OSM junction {osm_node} no longer connects the expected named streets')
        node_index = node_indices[osm_node]
        pins.append({'id': pin_id, 'name': ' / '.join(names), 'coordinate': graph['nodes'][node_index],
                     'nodeId': node_index, 'osmNodeId': str(osm_node), 'kind': 'public-road-junction',
                     'osmWayIds': sorted(str(way) for way in connected[osm_node] if ways[way][1].get('name') in names)})
    start, end = [pin['nodeId'] for pin in pins]
    distance = path_distance(graph, start, end)
    reverse = path_distance(graph, end, start)
    if not distance or not reverse:
        raise ValueError('Curated OSM junctions must have an admissible route in both directions')
    return pins, distance, reverse


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('pbf', type=Path, help='public Geofabrik Togo .osm.pbf file')
    parser.add_argument('--source', default=SOURCE, help='authoritative URL for the input snapshot')
    parser.add_argument('--output', type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument('--list-anchors', action='store_true', help='show routable junctions between named streets without writing a bundle')
    args = parser.parse_args()
    digest = sha256()
    with args.pbf.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
    source_hash = digest.hexdigest()
    if args.source == SOURCE and source_hash != SOURCE_SHA256:
        parser.error('Input does not match the pinned public snapshot. Pass its authoritative URL with --source if deliberate.')
    nodes, barriers, ways, relations, timestamp = read_extract(args.pbf)
    graph, stats, node_indices, raw_edges = make_graph(ways, nodes, barriers, relations)
    junctions = public_junctions(raw_edges, ways, nodes)
    if args.list_anchors:
        for node, names in sorted(junctions.items()):
            print(node, *nodes[node], ' / '.join(names))
        print(json.dumps(dict(stats), sort_keys=True))
        return
    pins, distance, reverse = curated_anchors(junctions, graph, node_indices, raw_edges, ways)
    visual = make_map(ways, nodes)
    export = {
        'schemaVersion': 1,
        'metadata': {
            'bounds': BOUNDS, 'center': CENTER, 'source': args.source, 'sourceSha256': source_hash,
            'dataTimestamp': datetime.fromtimestamp(timestamp, timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'),
            'attribution': '© OpenStreetMap contributors', 'attributionUrl': 'https://www.openstreetmap.org/copyright',
            'license': 'ODbL-1.0', 'demoPins': pins, 'routingCoverage': dict(sorted(stats.items())),
        },
        'map': visual,
        'routing': graph,
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(export, ensure_ascii=False, separators=(',', ':')) + '\n', encoding='utf-8')
    print(f'{args.output}: {len(visual["roads"])} lines, {len(visual["areas"])} polygons, '
          f'{len(graph["nodes"])} nodes, {len(graph["edges"])} edges, {len(graph["restrictedTurns"])} turn pairs')
    print(f'Public pilot junctions: {distance} m outbound, {reverse} m return')
    print(json.dumps(dict(stats), sort_keys=True))


if __name__ == '__main__':
    main()
