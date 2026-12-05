#!/usr/bin/env python3
"""Validate exported Alisa Blockbench mesh data without modifying it."""
from __future__ import annotations
import json
import math
import sys
import struct
from pathlib import Path

DEFAULT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/alisacompanion/geo/alisa_meshes.json"


def main() -> int:
    path = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT
    data = json.loads(path.read_text(encoding="utf-8"))
    errors: list[str] = []
    meshes = data.get("meshes", [])
    cubes = data.get("cubes", [])
    groups = data.get("groups", [])
    texture = data.get("texture", {})
    width, height = int(texture.get("width", 0)), int(texture.get("height", 0))
    triangle_count = 0
    # These groups are connected to the Minecraft animation rig. If one disappears
    # from the export, the corresponding body part silently stops following Idle/Walk/Sit.
    animated_groups = {"Head", "Body", "Right Arm", "Left Arm", "Right Leg", "Left Leg"}
    exported_groups = {
        group.get("name")
        for element in [*meshes, *cubes]
        for group in element.get("group_ancestry", [])
    }
    missing_animated_groups = animated_groups - exported_groups
    if missing_animated_groups:
        errors.append(f"missing animation rig groups: {sorted(missing_animated_groups)}")

    # Verify that Blockbench pivots line up with the corresponding vanilla PlayerModel
    # pivots after converting Blockbench's Y-down coordinates to Minecraft's Y-up model space.
    # Positive Blockbench X arms/legs map to Minecraft's left-side ModelParts.
    expected_pivots = {
        "Head": (0.0, 0.0, 0.0),
        "Body": (0.0, 0.0, 0.0),
        "Right Arm": (5.0, 2.0, 0.0),
        "Left Arm": (-5.0, 2.0, 0.0),
        "Right Leg": (1.9, 12.0, 0.0),
        "Left Leg": (-1.9, 12.0, 0.0),
    }
    source_group_map = {group.get("name"): group for group in groups}
    for group_name, expected in expected_pivots.items():
        group = source_group_map.get(group_name)
        if group is None:
            errors.append(f"missing source group definition for animation pivot: {group_name}")
            continue
        origin = group.get("origin", [])
        if len(origin) != 3:
            errors.append(f"{group_name}: invalid group origin {origin}")
            continue
        converted = (float(origin[0]), 24.0 - float(origin[1]), float(origin[2]))
        if any(abs(actual - target) > 0.02 for actual, target in zip(converted, expected)):
            errors.append(f"{group_name}: converted pivot {converted} does not match PlayerModel pivot {expected}")
    for mesh in meshes:
        vertices = mesh.get("vertices", {})
        ancestry = mesh.get("group_ancestry", [])
        if not ancestry:
            errors.append(f"{mesh.get('name')}: missing group ancestry")
        for tri_index, triangle in enumerate(mesh.get("triangles", [])):
            triangle_count += 1
            if len(triangle) != 3:
                errors.append(f"{mesh.get('name')}: triangle {tri_index} is not a triangle")
                continue
            for corner in triangle:
                key = corner.get("vertex")
                uv = corner.get("uv", [])
                if key not in vertices:
                    errors.append(f"{mesh.get('name')}: missing vertex {key}")
                if len(uv) != 2 or not all(isinstance(v, (int, float)) and math.isfinite(v) for v in uv):
                    errors.append(f"{mesh.get('name')}: invalid UV {uv}")
                elif width and height and not (0 <= uv[0] <= width and 0 <= uv[1] <= height):
                    errors.append(f"{mesh.get('name')}: UV outside {width}x{height}: {uv}")
    texture_path = DEFAULT.parents[1] / texture.get("file", "")
    if not texture_path.is_file():
        errors.append(f"texture file not found: {texture_path}")
    else:
        with texture_path.open("rb") as image_file:
            header = image_file.read(24)
        if len(header) < 24 or header[:8] != b"\x89PNG\r\n\x1a\n":
            errors.append(f"texture is not a valid PNG: {texture_path}")
        else:
            actual_width, actual_height = struct.unpack(">II", header[16:24])
            if (actual_width, actual_height) != (width, height):
                errors.append(f"texture dimensions are {actual_width}x{actual_height}, expected {width}x{height}")

    source_textures = data.get("source_textures", [])
    source_texture_map = {}
    for source_texture in source_textures:
        index = source_texture.get("index")
        tw, th = source_texture.get("width"), source_texture.get("height")
        if not isinstance(index, int) or not isinstance(tw, (int,float)) or not isinstance(th, (int,float)) or tw <= 0 or th <= 0:
            errors.append(f"invalid source texture metadata: {source_texture}")
        elif index in source_texture_map:
            errors.append(f"duplicate source texture index: {index}")
        else:
            source_texture_map[index] = (tw, th)

    valid_face_names = {"north", "east", "south", "west", "up", "down"}
    for cube in cubes:
        faces = cube.get("faces", {})
        if not all(axis in cube for axis in ("from", "to")):
            errors.append(f"{cube.get('name')}: missing cube bounds")
            continue
        if len(cube["from"]) != 3 or len(cube["to"]) != 3:
            errors.append(f"{cube.get('name')}: cube bounds must have 3 coordinates")
        else:
            if any(not math.isfinite(float(v)) for v in cube["from"] + cube["to"]):
                errors.append(f"{cube.get('name')}: non-finite cube bounds")
            if any(float(a) > float(b) for a, b in zip(cube["from"], cube["to"])):
                errors.append(f"{cube.get('name')}: inverted cube bounds")
        for face_name, face in faces.items():
            texture_index = face.get("texture")
            if texture_index is not None and texture_index not in source_texture_map:
                errors.append(f"{cube.get('name')}: {face_name} references unknown texture index {texture_index}")
            if face_name not in valid_face_names:
                errors.append(f"{cube.get('name')}: unknown face {face_name}")
            uv = face.get("uv")
            if not isinstance(uv, list) or len(uv) != 4 or not all(isinstance(v, (int,float)) and math.isfinite(v) for v in uv):
                errors.append(f"{cube.get('name')}: invalid {face_name} UV {uv}")
            elif width and height and (min(uv[0], uv[2]) < 0 or max(uv[0], uv[2]) > width or min(uv[1], uv[3]) < 0 or max(uv[1], uv[3]) > height):
                errors.append(f"{cube.get('name')}: {face_name} UV outside {width}x{height}: {uv}")
        missing_faces = valid_face_names - set(faces)
        if missing_faces:
            errors.append(f"{cube.get('name')}: missing faces {sorted(missing_faces)}")
        if not cube.get("group_ancestry"):
            errors.append(f"{cube.get('name')}: missing group ancestry")

    print(f"Format: {data.get('format')}")
    cube_triangle_count = sum(len(cube.get("faces", {})) * 2 for cube in cubes)
    print(f"Groups: {len(groups)} | meshes: {len(meshes)} | cubes: {len(cubes)}")
    print(f"Mesh triangles: {triangle_count} | cube triangles: {cube_triangle_count} | total: {triangle_count + cube_triangle_count}")
    print(f"Texture: {texture.get('source')} ({width}x{height})")
    if errors:
        print(f"FAILED: {len(errors)} issue(s)")
        for error in errors[:50]:
            print(" -", error)
        return 1
    print("OK: mesh references, triangle topology, mesh/cube UVs, cube bounds, group ancestry, animation-rig coverage and all six animation pivots are valid")
    print("NOTE: this validates exported data only; it does not verify Minecraft rendering or Forge compilation")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
