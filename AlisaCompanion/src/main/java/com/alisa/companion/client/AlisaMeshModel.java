package com.alisa.companion.client;

import com.alisa.companion.AlisaCompanion;
import com.mojang.logging.LogUtils;
import com.alisa.companion.entity.AlisaEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Blockbench geometry renderer for Alisa's original mesh and cube elements.
 * The existing AlisaModel remains the animation rig and a fallback if the geometry
 * resource cannot be loaded.
 */
public class AlisaMeshModel extends EntityModel<AlisaEntity> {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation GEOMETRY =
        new ResourceLocation(AlisaCompanion.MOD_ID, "geo/alisa_meshes.json");
    private static final float TEX_W = 128.0F;
    private static final float TEX_H = 128.0F;
    private static final float PIXEL_SCALE = 1.0F / 16.0F;

    private final AlisaModel animationRig;
    private static volatile List<Mesh> cachedMeshes;
    private static volatile boolean loadAttempted;

    public AlisaMeshModel(AlisaModel animationRig) {
        super(RenderType::entityCutoutNoCull);
        this.animationRig = animationRig;
    }

    @Override
    public void setupAnim(AlisaEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        // First pass preserves the source's exact static geometry. Bone-driven animation
        // will be connected after the model's pivot conventions are verified in-game.
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        List<Mesh> meshes = getMeshes();
        if (meshes.isEmpty()) return;

        poseStack.pushPose();
        poseStack.scale(PIXEL_SCALE, PIXEL_SCALE, PIXEL_SCALE);
        for (Mesh mesh : meshes) {
            poseStack.pushPose();
            applyGroupTransforms(poseStack, mesh.ancestry, animationRig);
            applyElementTransform(poseStack, mesh);
            applyHairStrandMotion(poseStack, mesh, animationRig);
            emitMesh(poseStack, consumer, mesh, packedLight, packedOverlay,
                red, green, blue, alpha);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void applyGroupTransforms(PoseStack poseStack, List<GroupTransform> ancestry, AlisaModel rig) {
        for (GroupTransform group : ancestry) {
            float px = group.origin[0];
            float py = 24.0F - group.origin[1];
            float pz = group.origin[2];
            poseStack.translate(px, py, pz);
            // Blockbench stores Euler angles in degrees. Reverse Y because model Y is inverted.
            poseStack.mulPose(Axis.ZP.rotationDegrees(-group.rotation[2]));
            poseStack.mulPose(Axis.YP.rotationDegrees(-group.rotation[1]));
            poseStack.mulPose(Axis.XP.rotationDegrees(group.rotation[0]));
            poseStack.translate(-px, -py, -pz);

            // Reuse only the animation angles from the Minecraft rig. Rotate around
            // the original Blockbench group pivot, not a separately baked PlayerModel
            // pivot, so the source geometry cannot drift if the two rigs differ slightly.
            // Do not copy ModelPart scale: the source mesh proportions must stay untouched.
            ModelPart animatedPart = rig.getPartForGroup(group.name);
            if (animatedPart != null) {
                poseStack.translate(px, py, pz);
                poseStack.mulPose(Axis.ZP.rotation(animatedPart.zRot));
                poseStack.mulPose(Axis.YP.rotation(animatedPart.yRot));
                poseStack.mulPose(Axis.XP.rotation(animatedPart.xRot));
                poseStack.translate(-px, -py, -pz);
            }
        }
    }

    private static void applyElementTransform(PoseStack poseStack, Mesh mesh) {
        float px = mesh.origin[0];
        float py = 24.0F - mesh.origin[1];
        float pz = mesh.origin[2];
        poseStack.translate(px, py, pz);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-mesh.rotation[2]));
        poseStack.mulPose(Axis.YP.rotationDegrees(-mesh.rotation[1]));
        poseStack.mulPose(Axis.XP.rotationDegrees(mesh.rotation[0]));
        poseStack.translate(-px, -py, -pz);
    }

    /** Adds subtle, independent secondary motion to the separately authored hair planes. */
    private static void applyHairStrandMotion(PoseStack poseStack, Mesh mesh, AlisaModel rig) {
        float angle;
        boolean sideStrand = false;
        switch (mesh.name) {
            case "Back Hair 1" -> angle = rig.getHairSwing(0);
            case "Back Hair 2" -> angle = rig.getHairSwing(1);
            case "Back Hair 3" -> angle = rig.getHairSwing(2);
            case "Side Right Hair" -> {
                angle = rig.getHairSwing(3);
                sideStrand = true;
            }
            default -> { return; }
        }
        if (Math.abs(angle) < 0.0001F) return;

        float px = mesh.origin[0];
        float py = 24.0F - mesh.origin[1];
        float pz = mesh.origin[2];
        poseStack.translate(px, py, pz);
        poseStack.mulPose(sideStrand ? Axis.ZP.rotation(angle) : Axis.XP.rotation(angle));
        poseStack.translate(-px, -py, -pz);
    }

    private static void emitMesh(PoseStack poseStack, VertexConsumer consumer, Mesh mesh,
                                 int light, int overlay, float red, float green,
                                 float blue, float alpha) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normalMatrix = poseStack.last().normal();
        for (Triangle triangle : mesh.triangles) {
            Point a = mesh.point(triangle.a);
            Point b = mesh.point(triangle.b);
            Point c = mesh.point(triangle.c);
            if (a == null || b == null || c == null) continue;

            Vec3 normal = b.position.subtract(a.position).cross(c.position.subtract(a.position));
            if (normal.lengthSqr() < 1.0E-10) continue;
            normal = normal.normalize();

            putVertex(consumer, pose, normalMatrix, a, normal, light, overlay, red, green, blue, alpha);
            putVertex(consumer, pose, normalMatrix, b, normal, light, overlay, red, green, blue, alpha);
            putVertex(consumer, pose, normalMatrix, c, normal, light, overlay, red, green, blue, alpha);
        }
    }

    private static void putVertex(VertexConsumer consumer, Matrix4f pose, Matrix3f normalMatrix,
                                  Point point, Vec3 normal, int light, int overlay,
                                  float red, float green, float blue, float alpha) {
        consumer.vertex(pose, (float) point.position.x, (float) point.position.y, (float) point.position.z)
            .color(red, green, blue, alpha)
            .uv(point.u / TEX_W, point.v / TEX_H)
            .overlayCoords(overlay)
            .uv2(light)
            .normal(normalMatrix, (float) normal.x, (float) normal.y, (float) normal.z)
            .endVertex();
    }

    public static boolean hasGeometry() {
        return !getMeshes().isEmpty();
    }

    private static List<Mesh> getMeshes() {
        if (loadAttempted) return cachedMeshes == null ? List.of() : cachedMeshes;
        synchronized (AlisaMeshModel.class) {
            if (loadAttempted) return cachedMeshes == null ? List.of() : cachedMeshes;
            loadAttempted = true;
            try {
                ResourceLocation location = GEOMETRY;
                Resource resource = net.minecraft.client.Minecraft.getInstance()
                    .getResourceManager().getResource(location).orElse(null);
                if (resource == null) throw new IllegalStateException("Missing " + location);
                try (InputStream stream = resource.open();
                     InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonArray sourceMeshes = root.getAsJsonArray("meshes");
                    List<Mesh> result = new ArrayList<>();
                    for (JsonElement element : sourceMeshes) {
                        Mesh mesh = parseMesh(element.getAsJsonObject());
                        if (!mesh.triangles.isEmpty()) result.add(mesh);
                    }
                    // The nine source cubes replace the hand-built fallback player geometry.
                    // They are converted to the same triangle representation as the meshes.
                    Map<Integer, float[]> sourceTextureSizes = parseTextureSizes(root.getAsJsonArray("source_textures"));
                    JsonArray sourceCubes = root.getAsJsonArray("cubes");
                    if (sourceCubes != null) {
                        for (JsonElement element : sourceCubes) {
                            Mesh cube = parseCube(element.getAsJsonObject(), sourceTextureSizes);
                            if (!cube.triangles.isEmpty()) result.add(cube);
                        }
                    }
                    cachedMeshes = List.copyOf(result);
                    LOGGER.info("Loaded Alisa Blockbench geometry: {} mesh/cube elements", cachedMeshes.size());
                }
            } catch (Exception exception) {
                LOGGER.error("Could not load Alisa Blockbench mesh geometry", exception);
                cachedMeshes = List.of();
            }
            return cachedMeshes;
        }
    }

    private static Mesh parseMesh(JsonObject json) {
        float[] origin = vec3(json.getAsJsonArray("origin"));
        Map<String, float[]> vertices = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("vertices").entrySet()) {
            vertices.put(entry.getKey(), vec3(entry.getValue().getAsJsonArray()));
        }
        List<Triangle> triangles = new ArrayList<>();
        for (JsonElement triangleElement : json.getAsJsonArray("triangles")) {
            JsonArray triangle = triangleElement.getAsJsonArray();
            if (triangle.size() != 3) continue;
            triangles.add(new Triangle(
                parseCorner(triangle.get(0).getAsJsonObject()),
                parseCorner(triangle.get(1).getAsJsonObject()),
                parseCorner(triangle.get(2).getAsJsonObject())));
        }
        List<GroupTransform> ancestry = new ArrayList<>();
        JsonArray groups = json.getAsJsonArray("group_ancestry");
        if (groups != null) {
            for (JsonElement groupElement : groups) {
                JsonObject group = groupElement.getAsJsonObject();
                ancestry.add(new GroupTransform(
                    group.get("name").getAsString(),
                    vec3(group.getAsJsonArray("origin")),
                    vec3(group.getAsJsonArray("rotation"))));
            }
        }
        float[] rotation = json.has("rotation") ? vec3(json.getAsJsonArray("rotation")) : new float[] {0, 0, 0};
        return new Mesh(json.has("name") ? json.get("name").getAsString() : "", origin, rotation, vertices, triangles, ancestry);
    }

    private static Map<Integer, float[]> parseTextureSizes(JsonArray sourceTextures) {
        Map<Integer, float[]> sizes = new HashMap<>();
        if (sourceTextures == null) return sizes;
        for (JsonElement element : sourceTextures) {
            JsonObject texture = element.getAsJsonObject();
            sizes.put(texture.get("index").getAsInt(), new float[] {
                texture.get("width").getAsFloat(), texture.get("height").getAsFloat()});
        }
        return sizes;
    }

    private static Mesh parseCube(JsonObject json, Map<Integer, float[]> sourceTextureSizes) {
        JsonArray from = json.getAsJsonArray("from");
        JsonArray to = json.getAsJsonArray("to");
        float x1 = from.get(0).getAsFloat(), y1 = from.get(1).getAsFloat(), z1 = from.get(2).getAsFloat();
        float x2 = to.get(0).getAsFloat(), y2 = to.get(1).getAsFloat(), z2 = to.get(2).getAsFloat();
        Map<String, float[]> vertices = new HashMap<>();
        List<Triangle> triangles = new ArrayList<>();
        JsonObject faces = json.getAsJsonObject("faces");

        // Each face is authored in Blockbench's top-left UV convention. The explicit
        // corner order below preserves the face orientation and supports reversed UV axes.
        addCubeFace(vertices, triangles, faces, "north", new float[][] {
            {x1,y2,z1},{x2,y2,z1},{x2,y1,z1},{x1,y1,z1}}, true, sourceTextureSizes);
        addCubeFace(vertices, triangles, faces, "east", new float[][] {
            {x2,y2,z1},{x2,y2,z2},{x2,y1,z2},{x2,y1,z1}}, true, sourceTextureSizes);
        addCubeFace(vertices, triangles, faces, "south", new float[][] {
            {x2,y2,z2},{x1,y2,z2},{x1,y1,z2},{x2,y1,z2}}, true, sourceTextureSizes);
        addCubeFace(vertices, triangles, faces, "west", new float[][] {
            {x1,y2,z2},{x1,y2,z1},{x1,y1,z1},{x1,y1,z2}}, true, sourceTextureSizes);
        addCubeFace(vertices, triangles, faces, "up", new float[][] {
            {x1,y2,z1},{x2,y2,z1},{x2,y2,z2},{x1,y2,z2}}, false, sourceTextureSizes);
        addCubeFace(vertices, triangles, faces, "down", new float[][] {
            {x1,y1,z2},{x2,y1,z2},{x2,y1,z1},{x1,y1,z1}}, false, sourceTextureSizes);

        List<GroupTransform> ancestry = new ArrayList<>();
        JsonArray groups = json.getAsJsonArray("group_ancestry");
        if (groups != null) {
            for (JsonElement groupElement : groups) {
                JsonObject group = groupElement.getAsJsonObject();
                ancestry.add(new GroupTransform(group.get("name").getAsString(),
                    vec3(group.getAsJsonArray("origin")), vec3(group.getAsJsonArray("rotation"))));
            }
        }
        float[] origin = json.has("origin") ? vec3(json.getAsJsonArray("origin")) : new float[] {0,0,0};
        float[] rotation = json.has("rotation") ? vec3(json.getAsJsonArray("rotation")) : new float[] {0,0,0};
        return new Mesh(json.has("name") ? json.get("name").getAsString() : "", origin, rotation, vertices, triangles, ancestry);
    }

    private static void addCubeFace(Map<String, float[]> vertices, List<Triangle> triangles,
                                    JsonObject faces, String faceName, float[][] positions,
                                    boolean reverseWinding, Map<Integer, float[]> sourceTextureSizes) {
        JsonObject face = faces.getAsJsonObject(faceName);
        if (face == null || !face.has("uv") || face.get("uv").isJsonNull()) return;
        JsonArray uv = face.getAsJsonArray("uv");
        if (uv.size() != 4) return;
        float uScale = 1.0F, vScale = 1.0F;
        if (face.has("texture") && !face.get("texture").isJsonNull()) {
            float[] sourceSize = sourceTextureSizes.get(face.get("texture").getAsInt());
            if (sourceSize != null && sourceSize[0] > 0 && sourceSize[1] > 0) {
                uScale = TEX_W / sourceSize[0];
                vScale = TEX_H / sourceSize[1];
            }
        }
        float u1 = uv.get(0).getAsFloat() * uScale, v1 = uv.get(1).getAsFloat() * vScale;
        float u2 = uv.get(2).getAsFloat() * uScale, v2 = uv.get(3).getAsFloat() * vScale;
        float[][] uvCorners = new float[][] {{u1,v1},{u2,v1},{u2,v2},{u1,v2}};
        int rotation = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
        int shift = Math.floorMod(rotation / 90, 4);
        for (int i = 0; i < 4; i++) {
            String key = faceName + "_" + i;
            vertices.put(key, positions[i]);
        }
        Corner a = new Corner(faceName + "_0", uvCorners[0][0], uvCorners[0][1]);
        Corner b = new Corner(faceName + "_1", uvCorners[1][0], uvCorners[1][1]);
        Corner c = new Corner(faceName + "_2", uvCorners[2][0], uvCorners[2][1]);
        Corner d = new Corner(faceName + "_3", uvCorners[3][0], uvCorners[3][1]);
        // Reassign UVs for Blockbench face rotation without changing vertex positions.
        if (shift != 0) {
            a = new Corner(a.vertex, uvCorners[Math.floorMod(0 - shift,4)][0], uvCorners[Math.floorMod(0 - shift,4)][1]);
            b = new Corner(b.vertex, uvCorners[Math.floorMod(1 - shift,4)][0], uvCorners[Math.floorMod(1 - shift,4)][1]);
            c = new Corner(c.vertex, uvCorners[Math.floorMod(2 - shift,4)][0], uvCorners[Math.floorMod(2 - shift,4)][1]);
            d = new Corner(d.vertex, uvCorners[Math.floorMod(3 - shift,4)][0], uvCorners[Math.floorMod(3 - shift,4)][1]);
        }
        if (reverseWinding) {
            triangles.add(new Triangle(a,c,b));
            triangles.add(new Triangle(a,d,c));
        } else {
            triangles.add(new Triangle(a,b,c));
            triangles.add(new Triangle(a,c,d));
        }
    }

    private static Corner parseCorner(JsonObject json) {
        JsonArray uv = json.getAsJsonArray("uv");
        return new Corner(json.get("vertex").getAsString(),
            uv.get(0).getAsFloat(), uv.get(1).getAsFloat());
    }

    private static float[] vec3(JsonArray array) {
        return new float[] { array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat() };
    }

    private record GroupTransform(String name, float[] origin, float[] rotation) { }
    private record Corner(String vertex, float u, float v) { }
    private record Triangle(Corner a, Corner b, Corner c) { }

    private static final class Point {
        final Vec3 position;
        final float u, v;
        Point(Vec3 position, float u, float v) { this.position = position; this.u = u; this.v = v; }
    }

    private static final class Mesh {
        final String name;
        final float[] origin;
        final float[] rotation;
        final Map<String, float[]> vertices;
        final List<Triangle> triangles;
        final List<GroupTransform> ancestry;
        Mesh(String name, float[] origin, float[] rotation, Map<String, float[]> vertices, List<Triangle> triangles,
             List<GroupTransform> ancestry) {
            this.name = name; this.origin = origin; this.rotation = rotation; this.vertices = vertices;
            this.triangles = triangles; this.ancestry = ancestry;
        }
        Point point(Corner corner) {
            float[] local = vertices.get(corner.vertex);
            if (local == null) return null;
            // Blockbench model coordinates: X/Z are centered, Y grows upward in the export.
            float x = origin[0] + local[0];
            float y = 24.0F - (origin[1] + local[1]);
            float z = origin[2] + local[2];
            return new Point(new Vec3(x, y, z), corner.u, corner.v);
        }
    }
}
