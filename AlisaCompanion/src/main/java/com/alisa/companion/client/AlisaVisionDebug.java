package com.alisa.companion.client;

import com.alisa.companion.AlisaConfig;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.entity.AlisaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client visualization of Alisa's server-authoritative vision scan. */
@Mod.EventBusSubscriber(modid = AlisaCompanion.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AlisaVisionDebug {
    private static final double RANGE = 32.0D;
    private static final double HALF_ANGLE_COS = Math.cos(Math.toRadians(60.0D));
    private static final int VERTICAL_RANGE = 12;
    private static final int SCAN_INTERVAL = 20;
    private static final int REPORT_INTERVAL = 40;

    private static final List<AABB> BLOCK_FRAMES = new ArrayList<>();
    private static final List<AABB> MEMORY_FRAMES = new ArrayList<>();
    private static final List<AABB> SAFE_NODE_FRAMES = new ArrayList<>();
    private static final List<AABB> ENTITY_FRAMES = new ArrayList<>();
    private static List<BlockPos> knownVisionPlan = List.of();
    private static Vec3 fieldOrigin;
    private static Vec3 fieldForward;
    private static Vec3 fieldRight;
    private static AlisaEntity trackedAlisa;
    private static int scanTicker;
    private static int reportTicker;
    private static int pathReportTicker;

    private AlisaVisionDebug() { }

    public static void togglePath(net.minecraft.world.entity.player.Player player) {
        AlisaConfig.setPathEnabled(!AlisaConfig.isPathEnabled());
        if (!AlisaConfig.isPathEnabled()) {
            // The waypoint marker belongs to the path layer; vision data remains untouched.
        }
        sendDisplayStatus(player, "Путь", AlisaConfig.isPathEnabled());
    }

    public static void toggleVision(net.minecraft.world.entity.player.Player player) {
        AlisaConfig.setVisionEnabled(!AlisaConfig.isVisionEnabled());
        if (!AlisaConfig.isVisionEnabled()) {
            BLOCK_FRAMES.clear();
            MEMORY_FRAMES.clear();
            SAFE_NODE_FRAMES.clear();
            ENTITY_FRAMES.clear();
            reportTicker = 0;
        }
        sendDisplayStatus(player, "Взгляд", AlisaConfig.isVisionEnabled());
    }

    private static void sendDisplayStatus(net.minecraft.world.entity.player.Player player, String layer, boolean enabled) {
        if (player != null) {
            player.displayClientMessage(Component.literal("Отображатель — " + layer + ": "
                + (enabled ? "включён" : "выключен")
                + " | Путь: " + (AlisaConfig.isPathEnabled() ? "ВКЛ" : "ВЫКЛ")
                + " | Взгляд: " + (AlisaConfig.isVisionEnabled() ? "ВКЛ" : "ВЫКЛ")), true);
        }
    }

    public static boolean isPathEnabled() {
        return AlisaConfig.isPathEnabled();
    }

    public static boolean isVisionEnabled() {
        return AlisaConfig.isVisionEnabled();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || (!AlisaConfig.isVisionEnabled() && !AlisaConfig.isPathEnabled())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            clear();
            return;
        }
        if (++scanTicker < SCAN_INTERVAL) return;
        scanTicker = 0;

        AlisaEntity alisa = mc.level.getEntitiesOfClass(AlisaEntity.class,
                mc.player.getBoundingBox().inflate(64.0D),
                candidate -> candidate.isAlive() && candidate.isTame())
            .stream().min((a, b) -> {
                if (a.hasTestWaypoint() != b.hasTestWaypoint()) return a.hasTestWaypoint() ? -1 : 1;
                return Double.compare(a.distanceToSqr(mc.player), b.distanceToSqr(mc.player));
            }).orElse(null);

        if (alisa == null) {
            clear();
            return;
        }

        trackedAlisa = alisa;
        knownVisionPlan = AlisaConfig.isPathEnabled() && alisa.hasDebugTarget()
            ? alisa.findKnownVisionPath(alisa.blockPosition(), alisa.getDebugTarget())
            : List.of();
        if (AlisaConfig.isPathEnabled() && ++pathReportTicker >= REPORT_INTERVAL) {
            pathReportTicker = 0;
            int[] counts = countPathBranches(alisa, mc);
            if (counts[0] + counts[1] > 0) {
                mc.player.displayClientMessage(Component.literal("[ALISA PATH] Варианты продолжения: "
                    + (counts[0] + counts[1]) + " | доступны: " + counts[0]
                    + " | запрещены: " + counts[1]), false);
            }
            if (alisa.hasDebugTarget()) {
                int knownNodes = alisa.getKnownSafeNavigationNodes().size();
                int knownEdges = alisa.getKnownNavigationEdges().size();
                String previewStatus = knownVisionPlan.isEmpty()
                    ? "расчётный маршрут не найден"
                    : "расчётный маршрут: " + knownVisionPlan.size() + " точек";
                mc.player.displayClientMessage(Component.literal("[ALISA MEMORY PATH] "
                    + previewStatus + " | безопасных точек: " + knownNodes
                    + " | связей: " + knownEdges
                    + " | это предварительный маршрут по памяти"), false);
            }
        }
        if (!AlisaConfig.isVisionEnabled()) {
            BLOCK_FRAMES.clear();
            ENTITY_FRAMES.clear();
            return;
        }
        Vec3 eye = alisa.getEyePosition();
        Vec3 forward = getLookDirection(alisa);
        Vec3 right = new Vec3(forward.z, 0.0D, -forward.x);
        if (right.lengthSqr() < 1.0E-5D) right = new Vec3(1.0D, 0.0D, 0.0D);
        right = right.normalize();
        fieldOrigin = eye;
        fieldForward = forward;
        fieldRight = right;

        BLOCK_FRAMES.clear();
        MEMORY_FRAMES.clear();
        SAFE_NODE_FRAMES.clear();
        ENTITY_FRAMES.clear();
        Map<String, Integer> blockCounts = new LinkedHashMap<>();
        Map<String, Integer> blockKinds = new LinkedHashMap<>();
        Map<String, Integer> entityCounts = new LinkedHashMap<>();
        java.util.Set<Long> currentlyVisible = new java.util.HashSet<>();
        for (BlockPos visiblePos : alisa.getVisionBlockPositions()) {
            currentlyVisible.add(visiblePos.asLong());
            if (!mc.level.hasChunkAt(visiblePos)) continue;
            BlockState state = mc.level.getBlockState(visiblePos);
            if (state.isAir()) continue;

            String name = state.getBlock().getName().getString();
            blockCounts.merge(name, 1, Integer::sum);
            blockKinds.merge(classifyBlock(state, mc, visiblePos), 1, Integer::sum);

            VoxelShape outlineShape = state.getShape(mc.level, visiblePos);
            AABB blockFrame = outlineShape.isEmpty()
                ? new AABB(visiblePos)
                : outlineShape.bounds().move(visiblePos);
            BLOCK_FRAMES.add(blockFrame.inflate(0.002D));
        }

        // Remembered positions are prior observations, not a claim that the
        // block is still present in the world.
        List<AlisaEntity.VisionCell> rememberedCells = alisa.getRememberedVisionCells();
        int rememberedAir = 0;
        int rememberedSolid = 0;
        int rememberedFluid = 0;
        int rememberedHazard = 0;
        for (AlisaEntity.VisionCell cell : rememberedCells) {
            if (cell.kind() == 0) rememberedAir++;
            else if (cell.kind() == 1) rememberedSolid++;
            else if (cell.kind() == 2) rememberedFluid++;
            else if (cell.kind() == 4) rememberedHazard++;
        }

        for (BlockPos rememberedPos : alisa.getRememberedVisionBlocks()) {
            if (currentlyVisible.contains(rememberedPos.asLong())
                || !mc.level.hasChunkAt(rememberedPos)) continue;
            // A unit outline marks a remembered location, not the current live shape:
            // the block may have changed since Alisa last observed it.
            MEMORY_FRAMES.add(new AABB(rememberedPos).inflate(0.004D));
        }

        List<BlockPos> safeNodes = alisa.getKnownSafeNavigationNodes();
        for (BlockPos safeNode : safeNodes) {
            SAFE_NODE_FRAMES.add(new AABB(safeNode).inflate(0.025D));
        }
        int safeEdgeCount = alisa.getKnownNavigationEdges().size();

        for (Entity entity : mc.level.getEntities(alisa, alisa.getBoundingBox().inflate(RANGE),
                candidate -> candidate != mc.player && candidate.isAlive())) {
            Vec3 delta = entity.getBoundingBox().getCenter().subtract(eye);
            if (delta.lengthSqr() > RANGE * RANGE || delta.lengthSqr() < 0.01D) continue;
            if (delta.normalize().dot(forward) < HALF_ANGLE_COS) continue;
            if (!alisa.hasLineOfSight(entity)) continue;
            String name = entity instanceof AlisaEntity
                ? "Алиса (другая)" : entity.getType().getDescription().getString();
            entityCounts.merge(name, 1, Integer::sum);
            ENTITY_FRAMES.add(entity.getBoundingBox().inflate(0.04D));
        }

        if (++reportTicker >= REPORT_INTERVAL) {
            reportTicker = 0;
            mc.player.displayClientMessage(Component.literal(buildReport(blockCounts, blockKinds, entityCounts, rememberedCells.size(),
                rememberedAir, rememberedSolid, rememberedFluid, rememberedHazard, safeNodes.size(), safeEdgeCount)), false);
        }
    }

    private static Vec3 getLookDirection(AlisaEntity alisa) {
        float headYaw = Mth.rotLerp(1.0F, alisa.yHeadRotO, alisa.yHeadRot);
        float headPitch = Mth.rotLerp(1.0F, alisa.xRotO, alisa.getXRot());
        double yaw = Math.toRadians(headYaw);
        double pitch = Math.toRadians(headPitch);
        double horizontalScale = Math.cos(pitch);
        return new Vec3(-Math.sin(yaw) * horizontalScale,
            -Math.sin(pitch), Math.cos(yaw) * horizontalScale).normalize();
    }

    private static String classifyBlock(BlockState state, Minecraft mc, BlockPos pos) {
        FluidState fluid = state.getFluidState();
        if (fluid.is(FluidTags.WATER)) return "Вода";
        if (fluid.is(FluidTags.LAVA)) return "Лава";
        if (!fluid.isEmpty()) return "Другая жидкость";

        if (state.getBlock() instanceof SlabBlock
            && state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE) {
            return "Полублок (плита)";
        }

        VoxelShape collision = state.getCollisionShape(mc.level, pos);
        if (collision.isEmpty()) return "Без столкновений";
        if (Shapes.block().equals(collision)) return "Полный блок";
        return "Неполный блок";
    }

    private static String buildReport(Map<String, Integer> blocks, Map<String, Integer> kinds,
                                      Map<String, Integer> entities, int rememberedCount,
                                      int rememberedAir, int rememberedSolid,
                                      int rememberedFluid, int rememberedHazard, int safeNodeCount, int safeEdgeCount) {
        StringBuilder out = new StringBuilder("[ALISA VISION] Радиус 32 | сектор 120° | данные сервера\nТИПЫ БЛОКОВ: ");
        if (kinds.isEmpty()) out.append("нет");
        else appendCounts(out, kinds);
        out.append("\nБЛОКИ: ");
        if (blocks.isEmpty()) out.append("ничего");
        else appendCounts(out, blocks);
        out.append("\nСУЩНОСТИ: ");
        if (entities.isEmpty()) out.append("никого");
        else appendCounts(out, entities);
        out.append("\nСейчас видно блоков: ").append(blocks.values().stream().mapToInt(Integer::intValue).sum())
            .append(" | в памяти ячеек: ").append(rememberedCount)
            .append(" (воздух: ").append(rememberedAir)
            .append(", опора/блоки: ").append(rememberedSolid)
            .append(", жидкости: ").append(rememberedFluid)
            .append(", опасные: ").append(rememberedHazard).append(')')
            .append(" | безопасных точек: ").append(safeNodeCount)
            .append(" | связей: ").append(safeEdgeCount)
            .append(" | сущностей: ").append(entities.values().stream().mapToInt(Integer::intValue).sum());
        return out.toString();
    }

    private static void appendCounts(StringBuilder out, Map<String, Integer> counts) {
        boolean first = true;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (!first) out.append(", ");
            out.append(entry.getKey()).append(" ×").append(entry.getValue());
            first = false;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if ((!AlisaConfig.isPathEnabled() && !AlisaConfig.isVisionEnabled())
            || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || trackedAlisa == null
            || !trackedAlisa.isAlive() || trackedAlisa.level().isClientSide == false) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || trackedAlisa.level() != mc.level) return;
        // Read the head yaw every render frame so the cone follows where Alisa is actually looking,
        // instead of holding an older scan direction or using her body yaw.
        fieldOrigin = trackedAlisa.getEyePosition();
        fieldForward = getLookDirection(trackedAlisa);
        fieldRight = new Vec3(fieldForward.z, 0.0D, -fieldForward.x);

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer lines = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        Matrix4f matrix = pose.last().pose();
        Matrix3f normalMatrix = pose.last().normal();

        if (AlisaConfig.isVisionEnabled()) {
            for (AABB box : MEMORY_FRAMES) {
                LevelRenderer.renderLineBox(pose, lines, box, 0.72F, 0.42F, 1.0F, 0.48F);
            }
            for (AABB box : SAFE_NODE_FRAMES) {
                LevelRenderer.renderLineBox(pose, lines, box, 0.18F, 1.0F, 0.35F, 0.9F);
            }
            for (AlisaEntity.NavigationEdge edge : trackedAlisa.getKnownNavigationEdges()) {
                Vec3 from = Vec3.atCenterOf(edge.from()).add(0.0D, 0.08D, 0.0D);
                Vec3 to = Vec3.atCenterOf(edge.to()).add(0.0D, 0.08D, 0.0D);
                if (edge.rise() > 0) {
                    line(lines, matrix, normalMatrix, from, to, 1.0F, 0.62F, 0.12F);
                } else if (edge.rise() < 0) {
                    line(lines, matrix, normalMatrix, from, to, 0.18F, 0.72F, 1.0F);
                } else {
                    line(lines, matrix, normalMatrix, from, to, 0.18F, 1.0F, 0.35F);
                }
            }
            for (AABB box : BLOCK_FRAMES) {
                LevelRenderer.renderLineBox(pose, lines, box, 0.2F, 0.85F, 1.0F, 0.95F);
            }
            for (AABB box : ENTITY_FRAMES) {
                LevelRenderer.renderLineBox(pose, lines, box, 1.0F, 0.25F, 0.25F, 1.0F);
            }
        }
        if (AlisaConfig.isPathEnabled()) {
            // Violet is the route calculated only from Alisa's remembered safe-node graph.
            // It is a preview and does not replace the live vanilla navigation path.
            for (int index = 0; index < knownVisionPlan.size(); index++) {
                BlockPos node = knownVisionPlan.get(index);
                AABB planBox = new AABB(node).inflate(0.055D);
                LevelRenderer.renderLineBox(pose, lines, planBox, 0.78F, 0.32F, 1.0F, 1.0F);
                if (index > 0) {
                    Vec3 from = Vec3.atCenterOf(knownVisionPlan.get(index - 1)).add(0.0D, 0.12D, 0.0D);
                    Vec3 to = Vec3.atCenterOf(node).add(0.0D, 0.12D, 0.0D);
                    line(lines, matrix, normalMatrix, from, to, 0.78F, 0.32F, 1.0F);
                }
            }
            List<BlockPos> route = decodePath(trackedAlisa.getDebugPath());
            BlockPos previous = trackedAlisa.blockPosition();
            for (int index = 0; index < route.size(); index++) {
                BlockPos node = route.get(index);
                if (index == 0 && node.distSqr(trackedAlisa.blockPosition()) <= 2.0D) {
                    // The first path node is commonly Alisa's current block, not her next step.
                } else {
                    AABB stepBox = new AABB(node).inflate(0.035D);
                    boolean selectedStep = index == 0 || (index == 1
                        && route.get(0).distSqr(trackedAlisa.blockPosition()) <= 2.0D);
                    LevelRenderer.renderLineBox(pose, lines, stepBox,
                        selectedStep ? 0.12F : 1.0F,
                        selectedStep ? 0.95F : 0.48F,
                        selectedStep ? 0.22F : 0.05F, 1.0F);
                }
                Vec3 from = Vec3.atCenterOf(previous).add(0.0D, 0.05D, 0.0D);
                Vec3 to = Vec3.atCenterOf(node).add(0.0D, 0.05D, 0.0D);
                line(lines, matrix, normalMatrix, from, to, 1.0F, 0.48F, 0.05F);
                previous = node;
            }

            // Nearby continuations are checked against collision, support and damaging blocks.
            // They are candidates, not fabricated full paths: orange means traversable,
            // red means rejected by the current local safety checks.
            java.util.Set<Long> seen = new java.util.HashSet<>();
            int checkedNodes = Math.min(route.size(), 24);
            for (int index = 0; index < checkedNodes; index++) {
                BlockPos base = route.get(index);
                for (int[] offset : NEIGHBOURS) {
                    BlockPos candidate = base.offset(offset[0], 0, offset[1]);
                    if (!seen.add(candidate.asLong()) || isOnRoute(route, candidate)) continue;
                    boolean safe = isSafeCandidate(trackedAlisa, candidate, mc);
                    LevelRenderer.renderLineBox(pose, lines, new AABB(candidate).inflate(0.025D),
                        safe ? 1.0F : 1.0F, safe ? 0.48F : 0.08F,
                        safe ? 0.05F : 0.08F, 0.9F);
                }
            }

            if (trackedAlisa.hasDebugTarget()) {
                BlockPos target = trackedAlisa.getDebugTarget();
                AABB marker = new AABB(target).inflate(0.08D);
                LevelRenderer.renderLineBox(pose, lines, marker, 1.0F, 0.08F, 0.08F, 1.0F);
                Vec3 center = new Vec3(target.getX() + 0.5D, target.getY() + 0.55D, target.getZ() + 0.5D);
                line(lines, matrix, normalMatrix, center.add(-0.35D, 0.0D, -0.35D),
                    center.add(0.35D, 0.0D, 0.35D), 1.0F, 0.08F, 0.08F);
                line(lines, matrix, normalMatrix, center.add(-0.35D, 0.0D, 0.35D),
                    center.add(0.35D, 0.0D, -0.35D), 1.0F, 0.08F, 0.08F);
                Vec3 markerBottom = new Vec3(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D);
                Vec3 markerTop = new Vec3(target.getX() + 0.5D, target.getY() + 1.25D, target.getZ() + 0.5D);
                line(lines, matrix, normalMatrix, markerBottom, markerTop, 1.0F, 0.08F, 0.08F);
            }
        }

        // The viewing sector is rendered only when the independent vision layer is enabled.
        if (AlisaConfig.isVisionEnabled()) {
            Vec3 farCenter = fieldOrigin.add(fieldForward.scale(RANGE));
            double halfWidth = Math.tan(Math.toRadians(60.0D)) * RANGE;
            Vec3 left = farCenter.add(fieldRight.scale(-halfWidth));
            Vec3 right = farCenter.add(fieldRight.scale(halfWidth));
            line(lines, matrix, normalMatrix, fieldOrigin, left, 1.0F, 0.85F, 0.15F);
            line(lines, matrix, normalMatrix, fieldOrigin, right, 1.0F, 0.85F, 0.15F);
            Vec3 previous = null;
            for (int i = 0; i <= 24; i++) {
                double angle = Math.toRadians(-60.0D + i * 5.0D);
                Vec3 point = fieldOrigin.add(fieldForward.scale(RANGE * Math.cos(angle)))
                    .add(fieldRight.scale(RANGE * Math.sin(angle)));
                if (previous != null) line(lines, matrix, normalMatrix, previous, point, 1.0F, 0.85F, 0.15F);
                previous = point;
            }
        }

        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
        pose.popPose();
    }


    private static final int[][] NEIGHBOURS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1},
        {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private static List<BlockPos> decodePath(String encoded) {
        List<BlockPos> result = new ArrayList<>();
        if (encoded == null || encoded.isEmpty()) return result;
        for (String part : encoded.split(";")) {
            String[] xyz = part.split(",");
            if (xyz.length != 3) continue;
            try {
                result.add(new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]),
                    Integer.parseInt(xyz[2])));
            } catch (NumberFormatException ignored) { }
        }
        return result;
    }

    private static boolean isOnRoute(List<BlockPos> route, BlockPos candidate) {
        for (BlockPos node : route) if (node.equals(candidate)) return true;
        return false;
    }

    private static boolean isSafeCandidate(AlisaEntity alisa, BlockPos feet, Minecraft mc) {
        BlockPos support = feet.below();
        BlockState supportState = mc.level.getBlockState(support);
        if (supportState.getCollisionShape(mc.level, support).isEmpty()) return false;
        BlockState feetState = mc.level.getBlockState(feet);
        BlockState headState = mc.level.getBlockState(feet.above());
        if (isDangerous(feetState) || isDangerous(headState) || isDangerous(supportState)) return false;
        if (feetState.getFluidState().is(FluidTags.LAVA)
            || headState.getFluidState().is(FluidTags.LAVA)
            || supportState.getFluidState().is(FluidTags.LAVA)) return false;
        double dx = feet.getX() + 0.5D - alisa.getX();
        double dy = feet.getY() - alisa.getY();
        double dz = feet.getZ() + 0.5D - alisa.getZ();
        AABB moved = alisa.getBoundingBox().move(dx, dy, dz);
        return mc.level.noCollision(alisa, moved);
    }

    private static boolean isDangerous(BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.FIRE)
            || state.is(net.minecraft.world.level.block.Blocks.SOUL_FIRE)
            || state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
            || state.is(net.minecraft.world.level.block.Blocks.CACTUS)
            || state.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)
            || state.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
            || state.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE);
    }

    private static int[] countPathBranches(AlisaEntity alisa, Minecraft mc) {
        List<BlockPos> route = decodePath(alisa.getDebugPath());
        java.util.Set<Long> seen = new java.util.HashSet<>();
        int possible = 0;
        int rejected = 0;
        for (int index = 0; index < Math.min(route.size(), 24); index++) {
            BlockPos base = route.get(index);
            for (int[] offset : NEIGHBOURS) {
                BlockPos candidate = base.offset(offset[0], 0, offset[1]);
                if (!seen.add(candidate.asLong()) || isOnRoute(route, candidate)) continue;
                if (isSafeCandidate(alisa, candidate, mc)) possible++;
                else rejected++;
            }
        }
        return new int[]{possible, rejected};
    }

    private static void line(VertexConsumer consumer, Matrix4f matrix, Matrix3f normalMatrix, Vec3 a, Vec3 b) {
        line(consumer, matrix, normalMatrix, a, b, 1.0F, 0.85F, 0.15F);
    }

    private static void line(VertexConsumer consumer, Matrix4f matrix, Matrix3f normalMatrix,
                             Vec3 a, Vec3 b, float red, float green, float blue) {
        consumer.vertex(matrix, (float) a.x, (float) a.y, (float) a.z)
            .color(red, green, blue, 1.0F)
            .normal(normalMatrix, 0.0F, 1.0F, 0.0F).endVertex();
        consumer.vertex(matrix, (float) b.x, (float) b.y, (float) b.z)
            .color(red, green, blue, 1.0F)
            .normal(normalMatrix, 0.0F, 1.0F, 0.0F).endVertex();
    }

    private static void clear() {
        BLOCK_FRAMES.clear();
        MEMORY_FRAMES.clear();
        SAFE_NODE_FRAMES.clear();
        ENTITY_FRAMES.clear();
        knownVisionPlan = List.of();
        fieldOrigin = null;
        fieldForward = null;
        fieldRight = null;
        trackedAlisa = null;
        reportTicker = 0;
    }
}
