package com.alisa.companion.entity;

import com.alisa.companion.registry.ModItems;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.world.SimpleMenuProvider;
import com.alisa.companion.menu.AlisaInventoryMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

public class AlisaEntity extends TamableAnimal implements GeoEntity {
    private static final String RELATIONSHIP_TAG = "AlisaRelationshipHalfPoints";
    private static final String RELATIONSHIP_TENTHS_TAG = "AlisaRelationshipTenths";
    private static final String LAST_GIFT_TAG = "AlisaLastGiftTime";
    private static final String BOUQUET_GIFT_STAGE_TAG = "AlisaBouquetGiftStage";
    private static final String BOUQUET_GIFT_STAGE_TIME_TAG = "AlisaBouquetGiftStageTime";
    private static final long GIFT_COOLDOWN_TICKS = 600L; // 30 секунд для обычных угощений.
    private static final long GIFT_VALUE_RECOVERY_TICKS = 1200L; // одна ступень ценности за минуту.
    private static final double FOLLOW_SPEED = 0.34D;
    private static final double WANDER_SPEED = 0.22D;

    // Fixed gameplay hitbox: cosmetic hair, clothing and accessories do not affect it.
    // Minecraft uses a square horizontal EntityDimensions footprint, so 12 px is used on X and Z.
    private static final float ALISA_HITBOX_WIDTH = 0.75F; // 12 / 16 blocks
    private static final float ALISA_STANDING_HEIGHT = 1.73F; // slightly above the 1.575-block model estimate
    private static final float ALISA_CROUCHING_HEIGHT = 1.46F; // rounded agreed crouch size
    private static final float ALISA_CRAWLING_HEIGHT = 0.55F; // rounded agreed crawl size

    private static final String QUEST_TYPE_TAG = "AlisaQuestType";
    private static final String QUEST_ITEM_TAG = "AlisaQuestItem";
    private static final String QUEST_PROGRESS_TAG = "AlisaQuestProgress";
    private static final String QUEST_FOODS_TAG = "AlisaQuestFoods";
    private static final String LAST_FOOD_QUEST_TAG = "AlisaLastFoodQuest";
    private static final String LAST_ARMOR_QUEST_TAG = "AlisaLastArmorQuest";
    private static final String LAST_DECOR_QUEST_TAG = "AlisaLastDecorQuest";
    private static final String LAST_QUEST_OFFER_TAG = "AlisaLastQuestOffer";

    private static final int QUEST_NONE = 0;
    private static final int QUEST_FOOD = 1;
    private static final int QUEST_ARMOR = 2;
    private static final int QUEST_DECOR = 3;
    private static final int FOOD_TYPES_REQUIRED = 3;
    private static final long QUEST_TYPE_COOLDOWN_TICKS = 1200L; // 1 минута между заданиями одного типа.
    private static final long AUTO_QUEST_OFFER_TICKS = 12000L;

    // Relationship is stored in tenths; legacy half-point saves are migrated on load.
    private int relationshipTenths = 0;
    private static final EntityDataAccessor<Integer> DATA_RELATIONSHIP_TENTHS =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.INT);
    private long lastGiftGameTime = Long.MIN_VALUE;
    // Bouquet value is tracked separately from food/sweets: 2, 1, 0.5, 0.5, then 0.
    private int bouquetGiftStage = 0;
    private long bouquetGiftStageTime = Long.MIN_VALUE;

    // Активное задание и защита от повторного получения награды.
    private int questType = QUEST_NONE;
    private String questItemId = "";
    private int questProgress = 0;
    private final List<String> questFoods = new ArrayList<>();
    private final AlisaInventory companionInventory = new AlisaInventory();
    private static final String HOTBAR_SLOT_TAG = "AlisaSelectedHotbarSlot";
    private static final EntityDataAccessor<ItemStack> DATA_SELECTED_HOTBAR_ITEM =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> DATA_OFFHAND_ITEM =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> DATA_HAS_TEST_WAYPOINT =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> DATA_TEST_WAYPOINT =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_TEST_WAYPOINT_ACTIVE =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_DEBUG_PATH =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<BlockPos> DATA_DEBUG_TARGET =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_HAS_DEBUG_TARGET =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_VISION_BLOCKS =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_VISION_MEMORY =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_VISION_CELLS =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.STRING);
    private int selectedHotbarSlot = 0;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private boolean teleportEnabled = true;
    private static final EntityDataAccessor<Boolean> DATA_TELEPORT_ENABLED =
        SynchedEntityData.defineId(AlisaEntity.class, EntityDataSerializers.BOOLEAN);
    // Last walkable node of the active player-placed waypoint route.
    private BlockPos waypointStandNode;
    // Prevent repeated jump commands for the same elevated route node.
    private BlockPos lastWaypointJumpNode;

    // Autonomous head scan. Yaw is a world-space target; the body follows
    // when the head reaches its +/-90 degree horizontal limit.
    private float scanTargetYaw;
    private float scanTargetPitch;
    private int scanPhaseTicks;
    private int scanPhase;
    private static final int VISION_SCAN_INTERVAL = 20;
    private static final int VISION_MEMORY_LIMIT = 512;
    private static final int VISION_SYNC_LIMIT = 128;
    private static final long VISION_MEMORY_TTL = 12000L;
    private static final int VISION_UNKNOWN = -1;
    private static final int VISION_AIR = 0;
    private static final int VISION_SOLID = 1;
    private static final int VISION_FLUID = 2;
    private static final int VISION_NON_COLLIDING = 3;
    private static final int VISION_DANGEROUS = 4;
    private int visionScanTicker;
    // Bounded observations: position -> observed block id, coarse collision class and last-seen tick.
    private final LinkedHashMap<Long, VisionCell> visionMemory = new LinkedHashMap<>();

    /** A server-observed cell. Kind values are the VISION_* constants above. */
    public record VisionCell(BlockPos pos, String blockId, int kind, long seenAt) { }
    /** A conservative connection between two observed safe stand positions. */
    public record NavigationEdge(BlockPos from, BlockPos to, int rise) { }
    private long lastFoodQuestTime = Long.MIN_VALUE;
    private long lastArmorQuestTime = Long.MIN_VALUE;
    private long lastDecorQuestTime = Long.MIN_VALUE;
    private long lastQuestOfferTime = Long.MIN_VALUE;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SELECTED_HOTBAR_ITEM, ItemStack.EMPTY);
        this.entityData.define(DATA_TELEPORT_ENABLED, true);
        this.entityData.define(DATA_RELATIONSHIP_TENTHS, 0);
        this.entityData.define(DATA_OFFHAND_ITEM, ItemStack.EMPTY);
        this.entityData.define(DATA_HAS_TEST_WAYPOINT, false);
        this.entityData.define(DATA_TEST_WAYPOINT, BlockPos.ZERO);
        this.entityData.define(DATA_TEST_WAYPOINT_ACTIVE, false);
        this.entityData.define(DATA_DEBUG_PATH, "");
        this.entityData.define(DATA_DEBUG_TARGET, BlockPos.ZERO);
        this.entityData.define(DATA_HAS_DEBUG_TARGET, false);
        this.entityData.define(DATA_VISION_BLOCKS, "");
        this.entityData.define(DATA_VISION_MEMORY, "");
        this.entityData.define(DATA_VISION_CELLS, "");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<AlisaEntity> movementController =
            new AnimationController<>(this, "movement", 5, state -> {
                if (this.isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.sleep"));
                }
                if (this.isInWaterOrBubble()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.swim"));
                }
                if (this.isPassenger()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.ride"));
                }
                if (this.isOrderedToSit()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.sit"));
                }
                if (this.isShiftKeyDown() || this.getPose() == Pose.CROUCHING
                    || this.getPose() == Pose.SWIMMING) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.sneak"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.walk"));
                }
                if (!this.getSelectedHotbarItem().isEmpty()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.hold"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop("animation.alisa.idle"));
            });
        movementController.triggerableAnim("boop",
            RawAnimation.begin().thenPlay("animation.alisa.attack"));
        controllers.add(movementController);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float height = pose == Pose.SWIMMING ? ALISA_CRAWLING_HEIGHT
            : pose == Pose.CROUCHING ? ALISA_CROUCHING_HEIGHT : ALISA_STANDING_HEIGHT;
        return EntityDimensions.scalable(ALISA_HITBOX_WIDTH, height);
    }

    public AlisaEntity(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        // Алиса может преодолевать ступени до одного блока; прыжок к следующему
        // узлу маршрута дополнительно инициируется в tick(), когда это действительно нужно.
        this.setMaxUpStep(1.0F);

        // Вода нежелательна, но остаётся запасным маршрутом.
        this.setPathfindingMalus(BlockPathTypes.WATER, 8.0F);
        this.setPathfindingMalus(BlockPathTypes.WATER_BORDER, 4.0F);

        // До внедрения проверки свойства OPEN запрещаем путь через любые люки:
        // это консервативнее, чем разрешить Алисе шагнуть над открытым проёмом.
        this.setPathfindingMalus(BlockPathTypes.TRAPDOOR, -1.0F);

        // Рыхлый снег не является безопасной опорой для обычного маршрута.
        this.setPathfindingMalus(BlockPathTypes.POWDER_SNOW, -1.0F);

        // Опасные поверхности исключаются из обычных маршрутов.
        this.setPathfindingMalus(BlockPathTypes.LAVA, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_OTHER, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_CAUTIOUS, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 16.0F);

        this.companionInventory.setChangeListener(this::syncSelectedHotbarItem);
    }

    /** Keeps the selected hotbar stack available to the client-side renderer and animations. */
    private void syncSelectedHotbarItem() {
        if (!this.level().isClientSide) {
            ItemStack selected = this.companionInventory.getItem(27 + this.selectedHotbarSlot);
            this.entityData.set(DATA_SELECTED_HOTBAR_ITEM, selected.copy());
            this.entityData.set(DATA_OFFHAND_ITEM, this.companionInventory.getItem(AlisaInventory.OFFHAND_SLOT).copy());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 24.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.25D)
            .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new AlisaWaypointGoal());
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, FOLLOW_SPEED, 5.0F, 2.0F, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, WANDER_SPEED));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        updateAutomaticPosture();
        updateAutonomousHeadLook();
        if (++visionScanTicker >= VISION_SCAN_INTERVAL) {
            visionScanTicker = 0;
            scanVisibleBlocks();
        }
        tryJumpTowardNextPathNode();
        if (this.tickCount % 4 == 0) syncDebugNavigation();
        if (!this.isTame()) return;

        Entity owner = this.getOwner();
        if (!(owner instanceof Player player)) return;

        // Если Аля сильно отстала, она пытается безопасно переместиться рядом с владельцем.
        // Закреплённую Алю не телепортируем.
        // A player waypoint is an explicit movement command: never interrupt it
        // by teleporting Alisa back toward the owner while she is following the route.
        if (teleportEnabled && !hasActiveTestWaypoint() && !this.isOrderedToSit()
            && this.distanceToSqr(player) > 144.0D) {
            for (int attempt = 0; attempt < 8; attempt++) {
                double offsetX = (this.random.nextDouble() - 0.5D) * 4.0D;
                double offsetZ = (this.random.nextDouble() - 0.5D) * 4.0D;
                if (this.randomTeleport(player.getX() + offsetX, player.getY(),
                    player.getZ() + offsetZ, true)) {
                    break;
                }
            }
        }

        if (this.questType != QUEST_NONE || this.distanceToSqr(player) > 64.0D) return;

        long now = this.level().getGameTime();
        if (lastQuestOfferTime == Long.MIN_VALUE) {
            lastQuestOfferTime = now;
            return;
        }
        if (now - lastQuestOfferTime >= AUTO_QUEST_OFFER_TICKS) {
            lastQuestOfferTime = now;
            startQuest(player, false);
        }
    }

    /**
     * Automatically chooses the smallest posture that clears both the current
     * space and the next nearby path node. This is server-side so the pose and
     * its real collision dimensions are synchronized to clients.
     */
    private void updateAutomaticPosture() {
        if (this.isPassenger() || this.isSleeping() || this.isOrderedToSit()
            || this.isInWaterOrBubble()) {
            return;
        }

        double probeX = this.getX();
        double probeY = this.getY();
        double probeZ = this.getZ();
        Path path = this.getNavigation().getPath();
        if (path != null && !path.isDone()) {
            net.minecraft.world.level.pathfinder.Node next = path.getNextNode();
            if (next != null) {
                double dx = next.x + 0.5D - this.getX();
                double dz = next.z + 0.5D - this.getZ();
                if (dx * dx + dz * dz <= 4.0D) {
                    probeX = next.x + 0.5D;
                    probeY = next.y;
                    probeZ = next.z + 0.5D;
                }
            }
        }

        boolean standingFits = canFitAt(this.getX(), this.getY(), this.getZ(), ALISA_STANDING_HEIGHT)
            && canFitAt(probeX, probeY, probeZ, ALISA_STANDING_HEIGHT);
        boolean crouchingFits = canFitAt(this.getX(), this.getY(), this.getZ(), ALISA_CROUCHING_HEIGHT)
            && canFitAt(probeX, probeY, probeZ, ALISA_CROUCHING_HEIGHT);
        boolean crawlingFits = canFitAt(this.getX(), this.getY(), this.getZ(), ALISA_CRAWLING_HEIGHT)
            && canFitAt(probeX, probeY, probeZ, ALISA_CRAWLING_HEIGHT);

        Pose desiredPose;
        if (standingFits) {
            desiredPose = Pose.STANDING;
        } else if (crouchingFits) {
            desiredPose = Pose.CROUCHING;
        } else if (crawlingFits) {
            desiredPose = Pose.SWIMMING;
        } else {
            // Do not force a larger hitbox into a space that cannot fit it.
            return;
        }

        if (this.getPose() != desiredPose) {
            this.setPose(desiredPose);
        }
    }

    /**
     * Slowly scans the surroundings while walking or standing. The head may
     * pitch through the full +/-90 degree range. Horizontally, the body turns
     * only after the head reaches its +/-90 degree limit.
     */
    private void updateAutonomousHeadLook() {
        if (this.isSleeping() || this.isOrderedToSit() || this.isPassenger()) return;

        if (scanPhaseTicks <= 0) {
            scanPhase = (scanPhase + 1) % 7;
            float bodyYaw = this.yBodyRot;
            switch (scanPhase) {
                case 0 -> {
                    scanTargetYaw = bodyYaw;
                    scanTargetPitch = 0.0F;
                }
                case 1 -> {
                    scanTargetYaw = bodyYaw - 180.0F;
                    scanTargetPitch = 0.0F;
                }
                case 2 -> {
                    scanTargetYaw = this.yBodyRot;
                    scanTargetPitch = -90.0F;
                }
                case 3 -> {
                    scanTargetYaw = this.yBodyRot;
                    scanTargetPitch = 0.0F;
                }
                case 4 -> {
                    scanTargetYaw = this.yBodyRot + 180.0F;
                    scanTargetPitch = 0.0F;
                }
                case 5 -> {
                    scanTargetYaw = this.yBodyRot;
                    scanTargetPitch = 90.0F;
                }
                default -> {
                    scanTargetYaw = this.yBodyRot;
                    scanTargetPitch = 0.0F;
                }
            }
            scanPhaseTicks = 45;
        }
        scanPhaseTicks--;

        float nextHeadYaw = net.minecraft.util.Mth.approachDegrees(
            this.getYHeadRot(), scanTargetYaw, 7.0F);
        float relativeYaw = net.minecraft.util.Mth.wrapDegrees(nextHeadYaw - this.yBodyRot);

        // Clamp the head to exactly +/-90 degrees. Once it reaches the limit,
        // rotate the body underneath it so the gaze can continue farther.
        if (relativeYaw > 90.0F) {
            float nextBodyYaw = net.minecraft.util.Mth.approachDegrees(
                this.yBodyRot, scanTargetYaw - 90.0F, 4.0F);
            this.setYRot(nextBodyYaw);
            this.yBodyRot = nextBodyYaw;
            nextHeadYaw = nextBodyYaw + 90.0F;
        } else if (relativeYaw < -90.0F) {
            float nextBodyYaw = net.minecraft.util.Mth.approachDegrees(
                this.yBodyRot, scanTargetYaw + 90.0F, 4.0F);
            this.setYRot(nextBodyYaw);
            this.yBodyRot = nextBodyYaw;
            nextHeadYaw = nextBodyYaw - 90.0F;
        }

        this.setYHeadRot(nextHeadYaw);
        float nextPitch = net.minecraft.util.Mth.approachDegrees(this.getXRot(), scanTargetPitch, 5.0F);
        this.setXRot(net.minecraft.util.Mth.clamp(nextPitch, -90.0F, 90.0F));
    }

    /**
     * Server-authoritative vision scan. Rays are sampled inside Alisa's 120-degree
     * view cone; opaque blocks stop a ray, while non-occluding blocks may be seen
     * through. Only observed block positions enter the persistent memory.
     */
    private void scanVisibleBlocks() {
        if (!this.isAlive() || this.isSleeping() || this.isOrderedToSit() || this.isPassenger()) return;

        Vec3 eye = this.getEyePosition();
        float baseYaw = this.getYHeadRot();
        float basePitch = this.getXRot();
        double yawRadians = Math.toRadians(baseYaw);
        double pitchRadians = Math.toRadians(basePitch);
        Vec3 forward = new Vec3(
            -Math.sin(yawRadians) * Math.cos(pitchRadians),
            -Math.sin(pitchRadians),
            Math.cos(yawRadians) * Math.cos(pitchRadians)
        ).normalize();

        Map<Long, VisionCell> visibleNow = new LinkedHashMap<>();
        double minDot = Math.cos(Math.toRadians(60.0D));

        scanRays:
        for (int yawOffset = -60; yawOffset <= 60; yawOffset += 15) {
            for (int pitchOffset = -60; pitchOffset <= 60; pitchOffset += 15) {
                float rayPitch = net.minecraft.util.Mth.clamp(basePitch + pitchOffset, -90.0F, 90.0F);
                double yaw = Math.toRadians(baseYaw + yawOffset);
                double pitch = Math.toRadians(rayPitch);
                Vec3 direction = new Vec3(
                    -Math.sin(yaw) * Math.cos(pitch),
                    -Math.sin(pitch),
                    Math.cos(yaw) * Math.cos(pitch)
                ).normalize();
                if (direction.dot(forward) < minDot) continue;

                for (double distance = 0.25D; distance <= 32.0D; distance += 0.25D) {
                    // Bound the synchronized snapshot so it always fits safely in entity data.
                    if (visibleNow.size() >= 256) break scanRays;
                    BlockPos pos = BlockPos.containing(eye.add(direction.scale(distance)));
                    if (!this.level().hasChunkAt(pos)) break;
                    var state = this.level().getBlockState(pos);
                    visibleNow.put(pos.asLong(), createVisionCell(pos, state, this.level(), this.level().getGameTime()));

                    // Opaque blocks stop a ray; transparent/non-occluding blocks and air
                    // remain observations, so a later planner can distinguish known space
                    // from places Alisa has never inspected.
                    if (state.canOcclude()) break;
                }
            }
        }

        long now = this.level().getGameTime();
        for (Map.Entry<Long, VisionCell> observation : visibleNow.entrySet()) {
            long packedPos = observation.getKey();
            visionMemory.remove(packedPos);
            visionMemory.put(packedPos, new VisionCell(observation.getValue().pos(),
                observation.getValue().blockId(), observation.getValue().kind(), now));
        }

        Iterator<Map.Entry<Long, VisionCell>> iterator = visionMemory.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, VisionCell> entry = iterator.next();
            if (now - entry.getValue().seenAt() > VISION_MEMORY_TTL) iterator.remove();
        }
        while (visionMemory.size() > VISION_MEMORY_LIMIT) {
            Iterator<Long> oldest = visionMemory.keySet().iterator();
            if (!oldest.hasNext()) break;
            oldest.next();
            oldest.remove();
        }

        StringBuilder synced = new StringBuilder();
        for (Map.Entry<Long, VisionCell> observation : visibleNow.entrySet()) {
            if (observation.getValue().kind() == VISION_AIR) continue;
            if (synced.length() > 0) synced.append(',');
            synced.append(observation.getKey());
        }
        this.entityData.set(DATA_VISION_BLOCKS, synced.toString());

        // Publish the bounded persistent memory separately from the latest scan.
        StringBuilder remembered = new StringBuilder();
        for (Map.Entry<Long, VisionCell> entry : visionMemory.entrySet()) {
            if (entry.getValue().kind() == VISION_AIR) continue;
            if (remembered.length() > 0) remembered.append(',');
            remembered.append(entry.getKey());
        }
        this.entityData.set(DATA_VISION_MEMORY, remembered.toString());

        // Keep the network snapshot smaller than the persistent memory. The complete
        // bounded map remains server-side and is written to entity NBT.
        StringBuilder cells = new StringBuilder();
        List<Map.Entry<Long, VisionCell>> recentCells = new ArrayList<>(visionMemory.entrySet());
        int firstRecentCell = Math.max(0, recentCells.size() - VISION_SYNC_LIMIT);
        for (int i = firstRecentCell; i < recentCells.size(); i++) {
            Map.Entry<Long, VisionCell> entry = recentCells.get(i);
            VisionCell cell = entry.getValue();
            if (cells.length() > 0) cells.append(';');
            cells.append(entry.getKey()).append('|').append(cell.kind()).append('|')
                .append(cell.blockId()).append('|').append(cell.seenAt());
        }
        this.entityData.set(DATA_VISION_CELLS, cells.toString());
    }

    /** Positions observed in the latest authoritative server-side scan. */
    public List<BlockPos> getVisionBlockPositions() {
        String encoded = this.entityData.get(DATA_VISION_BLOCKS);
        if (encoded.isEmpty()) return List.of();
        List<BlockPos> result = new ArrayList<>();
        for (String value : encoded.split(",")) {
            try {
                result.add(BlockPos.of(Long.parseLong(value)));
            } catch (NumberFormatException ignored) {
                // Ignore a malformed entry rather than breaking the client renderer.
            }
        }
        return result;
    }

    /** Returns the bounded server-observed map snapshot synchronized to the client. */
    public List<VisionCell> getRememberedVisionCells() {
        String encoded = this.entityData.get(DATA_VISION_CELLS);
        if (encoded.isEmpty()) return List.of();
        List<VisionCell> result = new ArrayList<>();
        for (String entry : encoded.split(";")) {
            String[] fields = entry.split("\\|", 4);
            if (fields.length != 4) continue;
            try {
                result.add(new VisionCell(BlockPos.of(Long.parseLong(fields[0])),
                    fields[2], Integer.parseInt(fields[1]), Long.parseLong(fields[3])));
            } catch (NumberFormatException ignored) {
                // Ignore malformed snapshot entries.
            }
        }
        return result;
    }

    /** Build conservative stand nodes from the synchronized vision snapshot. */
    public List<BlockPos> getKnownSafeNavigationNodes() {
        List<VisionCell> snapshot = getRememberedVisionCells();
        Map<Long, VisionCell> observed = new LinkedHashMap<>();
        for (VisionCell cell : snapshot) observed.put(cell.pos().asLong(), cell);

        List<BlockPos> nodes = new ArrayList<>();
        for (VisionCell feetCell : snapshot) {
            if (feetCell.kind() != VISION_AIR && feetCell.kind() != VISION_NON_COLLIDING) continue;
            BlockPos feet = feetCell.pos();
            VisionCell head = observed.get(feet.above().asLong());
            VisionCell support = observed.get(feet.below().asLong());
            if (head == null || support == null) continue;
            if (head.kind() != VISION_AIR && head.kind() != VISION_NON_COLLIDING) continue;
            if (support.kind() != VISION_SOLID) continue;
            nodes.add(feet.immutable());
        }
        return nodes;
    }

    /**
     * Connects observed safe stand positions using cardinal steps only.
     * A vertical difference of at most one block is retained as a transition
     * candidate; the future planner must still validate jump/landing mechanics.
     */
    public List<NavigationEdge> getKnownNavigationEdges() {
        List<BlockPos> safeNodes = getKnownSafeNavigationNodes();
        Map<Long, BlockPos> byPosition = new LinkedHashMap<>();
        for (BlockPos node : safeNodes) byPosition.put(node.asLong(), node);

        List<NavigationEdge> edges = new ArrayList<>();
        int[][] horizontal = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (BlockPos from : safeNodes) {
            for (int[] direction : horizontal) {
                for (int rise = -1; rise <= 1; rise++) {
                    BlockPos to = from.offset(direction[0], rise, direction[1]);
                    if (!byPosition.containsKey(to.asLong())) continue;
                    if (from.asLong() >= to.asLong()) continue;
                    edges.add(new NavigationEdge(from.immutable(), to.immutable(), rise));
                }
            }
        }
        return edges;
    }

    /**
     * Finds a weighted route through the currently synchronized safe-node graph.
     * Start and goal are snapped only to a known safe node within Manhattan distance 2.
     * This is a planning preview; it does not control entity movement.
     */
    public List<BlockPos> findKnownVisionPath(BlockPos start, BlockPos goal) {
        List<BlockPos> nodes = getKnownSafeNavigationNodes();
        if (nodes.isEmpty()) return List.of();

        BlockPos startNode = findNearestKnownSafeNode(nodes, start, 2);
        BlockPos goalNode = findNearestKnownSafeNode(nodes, goal, 2);
        if (startNode == null || goalNode == null) return List.of();
        if (startNode.equals(goalNode)) return List.of(startNode.immutable());

        Map<Long, Double> distances = new LinkedHashMap<>();
        Map<Long, Long> previous = new LinkedHashMap<>();
        Map<Long, BlockPos> positions = new LinkedHashMap<>();
        for (BlockPos node : nodes) {
            distances.put(node.asLong(), Double.POSITIVE_INFINITY);
            positions.put(node.asLong(), node);
        }

        long startKey = startNode.asLong();
        long goalKey = goalNode.asLong();
        distances.put(startKey, 0.0D);
        List<NavigationEdge> edges = getKnownNavigationEdges();
        List<Long> unvisited = new ArrayList<>(positions.keySet());

        while (!unvisited.isEmpty()) {
            Long currentKey = null;
            double bestDistance = Double.POSITIVE_INFINITY;
            for (Long candidate : unvisited) {
                double candidateDistance = distances.getOrDefault(candidate, Double.POSITIVE_INFINITY);
                if (candidateDistance < bestDistance) {
                    bestDistance = candidateDistance;
                    currentKey = candidate;
                }
            }
            if (currentKey == null || !Double.isFinite(bestDistance)) break;
            if (currentKey == goalKey) break;
            unvisited.remove(currentKey);

            BlockPos current = positions.get(currentKey);
            for (NavigationEdge edge : edges) {
                BlockPos neighbor = null;
                if (edge.from().asLong() == currentKey) neighbor = edge.to();
                else if (edge.to().asLong() == currentKey) neighbor = edge.from();
                if (neighbor == null) continue;

                long neighborKey = neighbor.asLong();
                if (!unvisited.contains(neighborKey)) continue;
                int rise = neighbor.getY() - current.getY();
                double edgeCost = rise > 0 ? 2.0D : rise < 0 ? 1.5D : 1.0D;
                double alternative = bestDistance + edgeCost;
                if (alternative < distances.getOrDefault(neighborKey, Double.POSITIVE_INFINITY)) {
                    distances.put(neighborKey, alternative);
                    previous.put(neighborKey, currentKey);
                }
            }
        }

        if (!previous.containsKey(goalKey)) return List.of();
        List<BlockPos> reversed = new ArrayList<>();
        long cursor = goalKey;
        reversed.add(positions.get(cursor).immutable());
        while (cursor != startKey) {
            Long parent = previous.get(cursor);
            if (parent == null) return List.of();
            cursor = parent;
            reversed.add(positions.get(cursor).immutable());
        }
        java.util.Collections.reverse(reversed);
        return reversed;
    }

    private BlockPos findNearestKnownSafeNode(List<BlockPos> nodes, BlockPos target, int maxManhattanDistance) {
        BlockPos nearest = null;
        int bestDistance = Integer.MAX_VALUE;
        for (BlockPos node : nodes) {
            int distance = Math.abs(node.getX() - target.getX())
                + Math.abs(node.getY() - target.getY())
                + Math.abs(node.getZ() - target.getZ());
            if (distance <= maxManhattanDistance && distance < bestDistance) {
                nearest = node;
                bestDistance = distance;
            }
        }
        return nearest;
    }

    /** Remembered positions synchronized from the server for the vision-memory overlay. */
    public List<BlockPos> getRememberedVisionBlocks() {
        String encoded = this.entityData.get(DATA_VISION_MEMORY);
        if (encoded.isEmpty()) return List.of();
        List<BlockPos> result = new ArrayList<>();
        for (String value : encoded.split(",")) {
            try {
                result.add(BlockPos.of(Long.parseLong(value)));
            } catch (NumberFormatException ignored) {
                // Ignore malformed memory entries.
            }
        }
        return result;
    }

    private static VisionCell createVisionCell(BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                               Level level, long seenAt) {
        int kind;
        if (state.isAir()) {
            kind = VISION_AIR;
        } else if (!state.getFluidState().isEmpty()) {
            kind = VISION_FLUID;
        } else if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
            || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
            || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.CAMPFIRE)
            || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.LAVA)) {
            kind = VISION_DANGEROUS;
        } else if (state.getCollisionShape(level, pos).isEmpty()) {
            kind = VISION_NON_COLLIDING;
        } else {
            kind = VISION_SOLID;
        }
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return new VisionCell(pos.immutable(), key == null ? "" : key.toString(), kind, seenAt);
    }

    private boolean canFitAt(double x, double feetY, double z, float height) {
        double halfWidth = ALISA_HITBOX_WIDTH / 2.0D;
        AABB candidate = new AABB(
            x - halfWidth, feetY, z - halfWidth,
            x + halfWidth, feetY + height, z + halfWidth
        );
        return this.level().noCollision(this, candidate);
    }

    /**
     * Ground navigation can calculate a one-block ascent but, depending on the
     * current movement state, the normal move controller may not start the jump
     * soon enough. Trigger it only when the next real path node is higher and
     * close enough to be the immediate obstacle.
     */
    private void tryJumpTowardNextPathNode() {
        if (!this.onGround() || this.isInWaterOrBubble() || this.isPassenger()) return;
        Path path = this.getNavigation().getPath();
        if (path == null || path.isDone()) {
            lastWaypointJumpNode = null;
            return;
        }
        net.minecraft.world.level.pathfinder.Node next = path.getNextNode();
        if (next == null) {
            lastWaypointJumpNode = null;
            return;
        }
        BlockPos jumpNode = next.asBlockPos();
        // Only issue one jump for each elevated node. The old per-tick trigger
        // repeatedly restarted the jump and made Alisa bounce in place.
        if (jumpNode.equals(lastWaypointJumpNode)) return;
        int rise = next.y - this.blockPosition().getY();
        if (rise <= 0 || rise > 1) return;
        double dx = next.x + 0.5D - this.getX();
        double dz = next.z + 0.5D - this.getZ();
        if (dx * dx + dz * dz <= 1.44D) {
            lastWaypointJumpNode = jumpNode;
            this.getJumpControl().jump();
        }
    }

    public Container getCompanionInventory() { return companionInventory; }
    public Container getCompanionEquipment() { return companionInventory; }

    public int getSelectedHotbarSlot() { return selectedHotbarSlot; }

    public void setSelectedHotbarSlot(int slot) {
        selectedHotbarSlot = Math.max(0, Math.min(8, slot));
        syncSelectedHotbarItem();
    }

    public ItemStack getSelectedHotbarItem() {
        return this.level().isClientSide
            ? this.entityData.get(DATA_SELECTED_HOTBAR_ITEM)
            : this.companionInventory.getItem(27 + this.selectedHotbarSlot);
    }

    public ItemStack getOffhandItem() {
        return this.level().isClientSide
            ? this.entityData.get(DATA_OFFHAND_ITEM)
            : this.companionInventory.getItem(AlisaInventory.OFFHAND_SLOT);
    }
    public boolean hasTestWaypoint() {
        return this.entityData.get(DATA_HAS_TEST_WAYPOINT);
    }

    public BlockPos getTestWaypoint() {
        return this.entityData.get(DATA_TEST_WAYPOINT);
    }

    public void setTestWaypoint(BlockPos destination) {
        if (this.level().isClientSide) return;
        this.entityData.set(DATA_TEST_WAYPOINT, destination.immutable());
        this.entityData.set(DATA_HAS_TEST_WAYPOINT, true);
        this.entityData.set(DATA_TEST_WAYPOINT_ACTIVE, true);
        this.navigation.stop();
    }

    private boolean hasActiveTestWaypoint() {
        return this.entityData.get(DATA_HAS_TEST_WAYPOINT)
            && this.entityData.get(DATA_TEST_WAYPOINT_ACTIVE);
    }

    private void finishTestWaypoint() {
        // Reaching the destination completes and clears the waypoint entirely.
        this.entityData.set(DATA_TEST_WAYPOINT_ACTIVE, false);
        this.entityData.set(DATA_HAS_TEST_WAYPOINT, false);
        this.entityData.set(DATA_HAS_DEBUG_TARGET, false);
        this.entityData.set(DATA_DEBUG_PATH, "");
        this.waypointStandNode = null;
        this.lastWaypointJumpNode = null;
        this.navigation.stop();
    }

    public void cancelTestWaypoint() {
        if (this.level().isClientSide || !hasTestWaypoint()) return;
        this.entityData.set(DATA_TEST_WAYPOINT_ACTIVE, false);
        this.entityData.set(DATA_HAS_TEST_WAYPOINT, false);
        this.entityData.set(DATA_HAS_DEBUG_TARGET, false);
        this.entityData.set(DATA_DEBUG_PATH, "");
        this.waypointStandNode = null;
        this.lastWaypointJumpNode = null;
        this.navigation.stop();
    }

    private final class AlisaWaypointGoal extends Goal {
        private int repathDelay;
        private int failedPathAttempts;
        private int noProgressTicks;
        private int progressCheckTicks;
        private double lastProgressX;
        private double lastProgressZ;
        private boolean waitingForRouteNotice;

        private AlisaWaypointGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return hasActiveTestWaypoint() && !isOrderedToSit();
        }

        @Override
        public boolean canContinueToUse() {
            return hasActiveTestWaypoint() && !isOrderedToSit();
        }

        @Override
        public void start() {
            repathDelay = 0;
            failedPathAttempts = 0;
            noProgressTicks = 0;
            progressCheckTicks = 0;
            lastProgressX = getX();
            lastProgressZ = getZ();
            waitingForRouteNotice = false;
            waypointStandNode = null;
            lastWaypointJumpNode = null;
            moveToWaypoint();
        }

        @Override
        public void tick() {
            if (!hasActiveTestWaypoint()) return;

            // A waypoint is complete only when Alisa is grounded on a full,
            // walkable support block near the actual final path node.
            if (isAtWaypointStandNode()) {
                finishTestWaypoint();
                return;
            }

            // A brief full stop must not silently finish or cancel the command.
            // If the mob has made no meaningful progress, discard the stale path
            // and calculate it again while keeping the original destination.
            if (++progressCheckTicks >= 20) {
                progressCheckTicks = 0;
                double dx = getX() - lastProgressX;
                double dz = getZ() - lastProgressZ;
                if (dx * dx + dz * dz < 0.0064D && !navigation.isDone()) {
                    noProgressTicks += 20;
                } else {
                    noProgressTicks = 0;
                    lastProgressX = getX();
                    lastProgressZ = getZ();
                }
            }

            if (noProgressTicks >= 40) {
                noProgressTicks = 0;
                lastProgressX = getX();
                lastProgressZ = getZ();
                navigation.stop();
                lastWaypointJumpNode = null;
                moveToWaypoint();
            } else if (navigation.isDone() && ++repathDelay >= 10) {
                repathDelay = 0;
                moveToWaypoint();
            }
        }

        private boolean isAtWaypointStandNode() {
            if (waypointStandNode == null || !onGround()) return false;

            double dx = getX() - (waypointStandNode.getX() + 0.5D);
            double dz = getZ() - (waypointStandNode.getZ() + 0.5D);
            if (dx * dx + dz * dz > 0.16D) return false;
            if (Math.abs(getY() - waypointStandNode.getY()) > 0.30D) return false;

            BlockPos support = waypointStandNode.below();
            return level().getBlockState(support)
                .isFaceSturdy(level(), support, Direction.UP);
        }

        private void moveToWaypoint() {
            if (!hasActiveTestWaypoint()) return;
            BlockPos target = getTestWaypoint();
            Path planned = navigation.createPath(target, 0);
            if (planned == null || !planned.canReach() || planned.getNodeCount() == 0) {
                failedPathAttempts++;
                // Keep the user's destination alive. Unloaded chunks, temporary
                // obstruction or a short-lived failed search must not erase it.
                if (failedPathAttempts >= 3 && !waitingForRouteNotice) {
                    waitingForRouteNotice = true;
                    Entity owner = getOwner();
                    if (owner instanceof Player player) {
                        player.displayClientMessage(Component.literal(
                            "Аля пока не видит безопасный путь. Она продолжит осмотр и попробует снова."), false);
                    }
                }
                repathDelay = -30;
                return;
            }

            failedPathAttempts = 0;
            waitingForRouteNotice = false;
            noProgressTicks = 0;
            lastProgressX = getX();
            lastProgressZ = getZ();
            waypointStandNode = planned.getNode(planned.getNodeCount() - 1).asBlockPos().immutable();
            lastWaypointJumpNode = null;
            // 0.5 made waypoint travel unnecessarily slow; 1.0 uses the mob's
            // configured movement speed without multiplying it by an extra penalty.
            navigation.moveTo(planned, 1.0D);
        }

        @Override
        public void stop() {
            navigation.stop();
            if (!hasActiveTestWaypoint()) waypointStandNode = null;
        }
    }


    /** Server navigation snapshot, synchronized for the optional client debug overlay. */
    private void syncDebugNavigation() {
        Path path = this.getNavigation().getPath();
        // Keep the last natural-wander destination and route visible after arrival.
        // A new navigation path replaces this snapshot; an explicit waypoint remains authoritative.
        if (path == null && !hasTestWaypoint()) return;
        StringBuilder encoded = new StringBuilder();
        BlockPos target = null;
        if (path != null && path.getNodeCount() > 0) {
            int count = Math.min(path.getNodeCount(), 128);
            for (int index = 0; index < count; index++) {
                BlockPos node = path.getNode(index).asBlockPos();
                if (encoded.length() > 0) encoded.append(';');
                encoded.append(node.getX()).append(',').append(node.getY()).append(',').append(node.getZ());
            }
            target = path.getTarget();
        }
        if (hasTestWaypoint()) {
            target = getTestWaypoint();
        }
        String nextPath = encoded.toString();
        if (!nextPath.equals(this.entityData.get(DATA_DEBUG_PATH))) {
            this.entityData.set(DATA_DEBUG_PATH, nextPath);
        }
        boolean hasTarget = target != null;
        if (this.entityData.get(DATA_HAS_DEBUG_TARGET) != hasTarget) {
            this.entityData.set(DATA_HAS_DEBUG_TARGET, hasTarget);
        }
        if (hasTarget && !target.equals(this.entityData.get(DATA_DEBUG_TARGET))) {
            this.entityData.set(DATA_DEBUG_TARGET, target.immutable());
        }
    }

    public String getDebugPath() {
        return this.entityData.get(DATA_DEBUG_PATH);
    }

    public boolean hasDebugTarget() {
        return this.entityData.get(DATA_HAS_DEBUG_TARGET);
    }

    public BlockPos getDebugTarget() {
        return this.entityData.get(DATA_DEBUG_TARGET);
    }

    public boolean isTeleportEnabled() {
        return this.level().isClientSide ? this.entityData.get(DATA_TELEPORT_ENABLED) : teleportEnabled;
    }

    public void toggleTeleport(Player player) {
        teleportEnabled = !teleportEnabled;
        this.entityData.set(DATA_TELEPORT_ENABLED, teleportEnabled);
        player.displayClientMessage(Component.literal("Автотелепортация Алисы: "
            + (teleportEnabled ? "включена" : "выключена") + "."), false);
    }

    public void openCompanionInventory(ServerPlayer player) {
        NetworkHooks.openScreen(player, new SimpleMenuProvider(
            (id, inventory, owner) -> new AlisaInventoryMenu(id, inventory, this),
            Component.literal("Инвентарь Алисы")), buffer -> buffer.writeVarInt(this.getId()));
    }

    public void sendRelationshipStatus(Player player) {
        player.displayClientMessage(Component.literal("Отношения с Алей: " + getRelationshipPoints()
            + "/99 — " + getRelationshipStatus()), false);
    }

    public void requestQuestFromMenu(Player player) {
        if (questType == QUEST_NONE) startQuest(player, true);
        else showQuestStatus(player);
    }

    public void sendDialogGreeting(Player player) {
        player.displayClientMessage(Component.literal("Аля: «Я здесь. Что будем делать?»"), false);
    }

    public void toggleStayHere(Player player) {
        boolean stayHere = !this.isOrderedToSit();
        this.setOrderedToSit(stayHere);
        this.navigation.stop();
        player.displayClientMessage(Component.literal(stayHere
            ? "Аля останется здесь." : "Аля снова будет следовать за тобой."), false);
    }

    public double getRelationshipPoints() {
        int value = this.level().isClientSide
            ? this.entityData.get(DATA_RELATIONSHIP_TENTHS) : relationshipTenths;
        return value / 10.0D;
    }

    public String getRelationshipStatus() {
        double points = getRelationshipPoints();
        if (points >= 90.0D) return "Партнёр";
        if (points >= 75.0D) return "Лпэшка";
        if (points >= 50.0D) return "Друг";
        if (points >= 25.0D) return "Помощник";
        if (points >= 10.0D) return "Знакомый";
        return "Незнакомец";
    }

    private void addRelationshipTenths(int amount) {
        relationshipTenths = Math.max(0, Math.min(990, relationshipTenths + amount));
        this.entityData.set(DATA_RELATIONSHIP_TENTHS, relationshipTenths);
    }

    private boolean isQuestTypeReady(long lastTime, long now) {
        return lastTime == Long.MIN_VALUE || now - lastTime >= QUEST_TYPE_COOLDOWN_TICKS;
    }

    private boolean isQuestFood(ItemStack stack) {
        return stack.isEdible() || stack.is(ModItems.CHOCOLATE.get()) || stack.is(ModItems.SODA.get());
    }

    private boolean isPreferredDecorationBlock(Block block) {
        return block == Blocks.OBSIDIAN
            || block == Blocks.AMETHYST_BLOCK
            || block == Blocks.QUARTZ_BLOCK
            || block == Blocks.SEA_LANTERN
            || block == Blocks.GLOWSTONE
            || block == Blocks.POLISHED_BLACKSTONE
            || block == Blocks.BLACK_CONCRETE
            || block == Blocks.WHITE_CONCRETE
            || block == Blocks.PINK_CONCRETE
            || block == Blocks.BLACK_WOOL
            || block == Blocks.WHITE_WOOL
            || block == Blocks.PINK_WOOL;
    }

    private List<Block> getAvailableDecorationBlocks(Player player) {
        List<Block> available = new ArrayList<>();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof BlockItem blockItem) {
                Block block = blockItem.getBlock();
                if (isPreferredDecorationBlock(block) && !available.contains(block)) {
                    available.add(block);
                }
            }
        }
        return available;
    }

    private void startQuest(Player player, boolean requested) {
        long now = this.level().getGameTime();
        List<Integer> available = new ArrayList<>();
        if (isQuestTypeReady(lastFoodQuestTime, now)) available.add(QUEST_FOOD);
        if (isQuestTypeReady(lastArmorQuestTime, now)) available.add(QUEST_ARMOR);
        if (isQuestTypeReady(lastDecorQuestTime, now) && !getAvailableDecorationBlocks(player).isEmpty()) {
            available.add(QUEST_DECOR);
        }

        if (available.isEmpty()) {
            player.displayClientMessage(Component.literal("Аля пока не придумала нового задания. Попробуй обратиться к ней позже."), false);
            return;
        }

        int selected = available.get(this.random.nextInt(available.size()));
        questType = selected;
        questProgress = 0;
        questFoods.clear();
        questItemId = "";

        if (selected == QUEST_FOOD) {
            lastFoodQuestTime = now;
            player.displayClientMessage(Component.literal("Аля: «Принеси мне три разных вида еды! Шоколад и газировка мне особенно нравятся»."), false);
        } else if (selected == QUEST_ARMOR) {
            lastArmorQuestTime = now;
            player.displayClientMessage(Component.literal("Аля: «Принеси мне любую часть брони! Чёрная или белая будет особенно красивой, розовая тоже подойдёт. Просто возьми броню в руку и нажми ПКМ по мне»."), false);
        } else {
            List<Block> blocks = getAvailableDecorationBlocks(player);
            Block requestedBlock = blocks.get(this.random.nextInt(blocks.size()));
            ResourceLocation id = ForgeRegistries.BLOCKS.getKey(requestedBlock);
            questItemId = id == null ? "" : id.toString();
            lastDecorQuestTime = now;
            player.displayClientMessage(Component.literal("Аля: «Поставь рядом со мной красивый блок для украшения нашего места: "
                + requestedBlock.getName().getString() + "»."), false);
        }

        lastQuestOfferTime = now;
        if (requested) {
            player.displayClientMessage(Component.literal("Задание принято. Выполни просьбу Алисы, чтобы получить очки отношений."), false);
        }
    }

    private void showQuestStatus(Player player) {
        if (questType == QUEST_NONE) {
            player.displayClientMessage(Component.literal("Активного задания нет. Попроси Алю о задании ещё раз."), true);
        } else if (questType == QUEST_FOOD) {
            player.displayClientMessage(Component.literal("Задание Алисы: принести три разных вида еды. Прогресс: "
                + questFoods.size() + "/" + FOOD_TYPES_REQUIRED + "."), true);
        } else if (questType == QUEST_ARMOR) {
            player.displayClientMessage(Component.literal("Задание Алисы: принеси любую часть брони. Возьми её в руку и нажми ПКМ по Але. Прогресс: "
                + questProgress + "/1."), true);
        } else if (questType == QUEST_DECOR) {
            player.displayClientMessage(Component.literal("Задание Алисы: поставить рядом блок "
                + questItemId + ". Подойди к Але и поставь его не дальше шести блоков."), true);
        }
    }

    private void completeQuest(Player player, int rewardHalfPoints, String message) {
        addRelationshipTenths(rewardHalfPoints * 5);
        player.displayClientMessage(Component.literal(message + " Отношения: "
            + getRelationshipPoints() + "/99 — " + getRelationshipStatus()), false);
        questType = QUEST_NONE;
        questItemId = "";
        questProgress = 0;
        questFoods.clear();
    }

    private InteractionResult tryProgressQuest(Player player, ItemStack stack) {
        if (questType == QUEST_FOOD && isQuestFood(stack)) {
            ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
            String key = itemId == null ? stack.getItem().toString() : itemId.toString();
            if (questFoods.contains(key)) {
                player.displayClientMessage(Component.literal("Аля: «Этот вид еды ты уже приносил. Попробуй что-нибудь другое!»"), true);
                return InteractionResult.CONSUME;
            }

            questFoods.add(key);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            player.displayClientMessage(Component.literal("Аля обрадовалась угощению! Разных видов еды: "
                + questFoods.size() + "/" + FOOD_TYPES_REQUIRED + "."), true);
            if (questFoods.size() >= FOOD_TYPES_REQUIRED) {
                completeQuest(player, 2, "Задание выполнено! Аля рада разнообразному угощению. Награда: +1 очко.");
            }
            return InteractionResult.CONSUME;
        }

        if (questType == QUEST_ARMOR && stack.getItem() instanceof ArmorItem armor) {
            int equipmentSlot = switch (armor.getType()) {
                case HELMET -> 0;
                case CHESTPLATE -> 1;
                case LEGGINGS -> 2;
                case BOOTS -> 3;
            };
            if (!companionInventory.getItem(36 + equipmentSlot).isEmpty()) {
                player.displayClientMessage(Component.literal("Слот для этой части брони уже занят. Сначала освободи его в инвентаре Алисы."), true);
                return InteractionResult.CONSUME;
            }
            ItemStack acceptedArmor = stack.copy();
            acceptedArmor.setCount(1);
            companionInventory.setItem(36 + equipmentSlot, acceptedArmor);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            completeQuest(player, 3, "Задание выполнено! Аля убрала броню в экипировку. Награда: +1,5 очка.");
            return InteractionResult.CONSUME;
        }
        if (questType != QUEST_NONE && !stack.isEmpty()) {
            String hint = questType == QUEST_FOOD
                ? "Аля просит еду. Передай ей три разных вида еды по одному."
                : questType == QUEST_ARMOR
                    ? "Аля просит броню. Возьми любую часть брони в руку и нажми ПКМ по ней."
                    : "Аля просит поставить указанный декоративный блок рядом с ней.";
            player.displayClientMessage(Component.literal(hint), true);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    public boolean hasActiveDecorationQuest() {
        return questType == QUEST_DECOR && !questItemId.isEmpty();
    }

    public boolean isRequestedDecorationBlock(Block block) {
        if (!hasActiveDecorationQuest()) return false;
        ResourceLocation requestedId = ResourceLocation.tryParse(questItemId);
        return requestedId != null && block == ForgeRegistries.BLOCKS.getValue(requestedId);
    }

    public void completeDecorationQuest(Player player) {
        if (this.level().isClientSide || !hasActiveDecorationQuest()) return;
        completeQuest(player, 4, "Задание выполнено! Аля довольна украшением. Награда: +2 очка.");
    }

    private InteractionResult tryAcceptGift(Player player, ItemStack stack) {
        // A bouquet is a gift, not food. Its diminishing value and recovery timer
        // are independent from the cooldown and rewards of edible treats.
        if (stack.is(ModItems.FLOWER_BOUQUET.get())) {
            long now = this.level().getGameTime();
            if (bouquetGiftStageTime != Long.MIN_VALUE && now > bouquetGiftStageTime) {
                long elapsed = now - bouquetGiftStageTime;
                int recoveredStages = (int) Math.min(5L, elapsed / GIFT_VALUE_RECOVERY_TICKS);
                if (recoveredStages > 0) {
                    bouquetGiftStage = Math.max(0, bouquetGiftStage - recoveredStages);
                }
            }

            int relationshipGain = switch (bouquetGiftStage) {
                case 0 -> 20; // +2
                case 1 -> 10; // +1
                case 2, 3 -> 5; // +0.5
                default -> 0;
            };
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (relationshipGain > 0) addRelationshipTenths(relationshipGain);
            bouquetGiftStage = Math.min(5, bouquetGiftStage + 1);
            bouquetGiftStageTime = now;

            String gainText = relationshipGain == 20 ? " (+2 к отношениям)"
                : relationshipGain == 10 ? " (+1 к отношениям)"
                : relationshipGain == 5 ? " (+0,5 к отношениям)" : " (отношения не изменились)";
            player.displayClientMessage(Component.literal("Але понравился букет цветов!" + gainText
                + " Отношения: " + getRelationshipPoints() + "/99 — " + getRelationshipStatus()), true);
            return InteractionResult.CONSUME;
        }

        boolean favorite = stack.is(ModItems.CHOCOLATE.get()) || stack.is(ModItems.SODA.get());
        boolean ordinary = stack.is(Items.COOKIE) || stack.is(Items.SWEET_BERRIES);
        if (!favorite && !ordinary) return InteractionResult.PASS;

        long now = this.level().getGameTime();
        if (lastGiftGameTime != Long.MIN_VALUE && now - lastGiftGameTime < GIFT_COOLDOWN_TICKS) {
            long remainingSeconds = (GIFT_COOLDOWN_TICKS - (now - lastGiftGameTime)) / 20L;
            player.displayClientMessage(Component.literal("Аля пока не хочет больше угощений. Попробуй снова через "
                + remainingSeconds + " сек."), true);
            return InteractionResult.CONSUME;
        }

        String giftName = stack.is(ModItems.CHOCOLATE.get()) ? "шоколад"
            : stack.is(ModItems.SODA.get()) ? "газировку" : "угощение";
        int relationshipGain = favorite ? 10 : 5;
        if (!player.getAbilities().instabuild) stack.shrink(1);
        addRelationshipTenths(relationshipGain);
        lastGiftGameTime = now;
        player.displayClientMessage(Component.literal("Але понравился " + giftName + "!"
            + " Отношения: " + getRelationshipPoints() + "/99 — " + getRelationshipStatus()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("AlisaInventoryV1", companionInventory.createTag());
        tag.putInt(HOTBAR_SLOT_TAG, selectedHotbarSlot);
        tag.putBoolean("AlisaTeleportEnabled", teleportEnabled);
        tag.putBoolean("AlisaHasTestWaypoint", hasTestWaypoint());
        tag.putBoolean("AlisaTestWaypointActive", hasActiveTestWaypoint());
        if (hasTestWaypoint()) tag.putLong("AlisaTestWaypoint", getTestWaypoint().asLong());
        tag.putInt(RELATIONSHIP_TENTHS_TAG, relationshipTenths);
        tag.putLong(LAST_GIFT_TAG, lastGiftGameTime);
        tag.putInt(BOUQUET_GIFT_STAGE_TAG, bouquetGiftStage);
        tag.putLong(BOUQUET_GIFT_STAGE_TIME_TAG, bouquetGiftStageTime);
        tag.putInt(QUEST_TYPE_TAG, questType);
        tag.putString(QUEST_ITEM_TAG, questItemId);
        tag.putInt(QUEST_PROGRESS_TAG, questProgress);

        ListTag foods = new ListTag();
        for (String food : questFoods) foods.add(StringTag.valueOf(food));
        tag.put(QUEST_FOODS_TAG, foods);

        tag.putLong(LAST_FOOD_QUEST_TAG, lastFoodQuestTime);
        tag.putLong(LAST_ARMOR_QUEST_TAG, lastArmorQuestTime);
        tag.putLong(LAST_DECOR_QUEST_TAG, lastDecorQuestTime);
        tag.putLong(LAST_QUEST_OFFER_TAG, lastQuestOfferTime);

        ListTag vision = new ListTag();
        for (Map.Entry<Long, VisionCell> entry : visionMemory.entrySet()) {
            VisionCell cell = entry.getValue();
            CompoundTag seenBlock = new CompoundTag();
            seenBlock.putLong("Pos", entry.getKey());
            seenBlock.putLong("Seen", cell.seenAt());
            seenBlock.putInt("Kind", cell.kind());
            seenBlock.putString("Block", cell.blockId());
            vision.add(seenBlock);
        }
        tag.put("AlisaVisionMemoryV2", vision);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        teleportEnabled = !tag.contains("AlisaTeleportEnabled") || tag.getBoolean("AlisaTeleportEnabled");
        this.entityData.set(DATA_TELEPORT_ENABLED, teleportEnabled);
        boolean hasWaypoint = tag.getBoolean("AlisaHasTestWaypoint");
        this.entityData.set(DATA_HAS_TEST_WAYPOINT, hasWaypoint);
        this.entityData.set(DATA_TEST_WAYPOINT,
            hasWaypoint ? BlockPos.of(tag.getLong("AlisaTestWaypoint")) : BlockPos.ZERO);
        this.entityData.set(DATA_TEST_WAYPOINT_ACTIVE,
            hasWaypoint && tag.getBoolean("AlisaTestWaypointActive"));
        // Old test inventory data is intentionally discarded; load only the new storage.
        if (tag.contains("AlisaInventoryV1", Tag.TAG_LIST)) {
            companionInventory.fromTag(tag.getList("AlisaInventoryV1", Tag.TAG_COMPOUND));
        }
        selectedHotbarSlot = tag.contains(HOTBAR_SLOT_TAG)
            ? Math.max(0, Math.min(8, tag.getInt(HOTBAR_SLOT_TAG))) : 0;
        syncSelectedHotbarItem();
        relationshipTenths = tag.contains(RELATIONSHIP_TENTHS_TAG)
            ? Math.max(0, Math.min(990, tag.getInt(RELATIONSHIP_TENTHS_TAG)))
            : Math.max(0, Math.min(198, tag.getInt(RELATIONSHIP_TAG))) * 5;
        this.entityData.set(DATA_RELATIONSHIP_TENTHS, relationshipTenths);
        lastGiftGameTime = tag.contains(LAST_GIFT_TAG) ? tag.getLong(LAST_GIFT_TAG) : Long.MIN_VALUE;
        bouquetGiftStage = Math.max(0, Math.min(5, tag.getInt(BOUQUET_GIFT_STAGE_TAG)));
        bouquetGiftStageTime = tag.contains(BOUQUET_GIFT_STAGE_TIME_TAG)
            ? tag.getLong(BOUQUET_GIFT_STAGE_TIME_TAG) : Long.MIN_VALUE;

        questType = Math.max(QUEST_NONE, Math.min(QUEST_DECOR, tag.getInt(QUEST_TYPE_TAG)));
        questItemId = tag.getString(QUEST_ITEM_TAG);
        questProgress = Math.max(0, tag.getInt(QUEST_PROGRESS_TAG));
        questFoods.clear();
        ListTag foods = tag.getList(QUEST_FOODS_TAG, Tag.TAG_STRING);
        for (int i = 0; i < foods.size(); i++) questFoods.add(foods.getString(i));

        lastFoodQuestTime = tag.contains(LAST_FOOD_QUEST_TAG) ? tag.getLong(LAST_FOOD_QUEST_TAG) : Long.MIN_VALUE;
        lastArmorQuestTime = tag.contains(LAST_ARMOR_QUEST_TAG) ? tag.getLong(LAST_ARMOR_QUEST_TAG) : Long.MIN_VALUE;
        lastDecorQuestTime = tag.contains(LAST_DECOR_QUEST_TAG) ? tag.getLong(LAST_DECOR_QUEST_TAG) : Long.MIN_VALUE;
        lastQuestOfferTime = tag.contains(LAST_QUEST_OFFER_TAG) ? tag.getLong(LAST_QUEST_OFFER_TAG) : Long.MIN_VALUE;

        visionMemory.clear();
        // V2 stores the observed block id and collision class. Fall back to V1
        // so worlds saved by the previous build keep their old coordinate memory.
        ListTag vision = tag.contains("AlisaVisionMemoryV2", Tag.TAG_LIST)
            ? tag.getList("AlisaVisionMemoryV2", Tag.TAG_COMPOUND)
            : tag.getList("AlisaVisionMemoryV1", Tag.TAG_COMPOUND);
        for (int i = 0; i < vision.size(); i++) {
            CompoundTag seenCell = vision.getCompound(i);
            if (!seenCell.contains("Pos") || !seenCell.contains("Seen")) continue;
            long packedPos = seenCell.getLong("Pos");
            int kind = seenCell.contains("Kind") ? seenCell.getInt("Kind") : VISION_UNKNOWN;
            String blockId = seenCell.getString("Block");
            visionMemory.put(packedPos, new VisionCell(BlockPos.of(packedPos), blockId, kind,
                seenCell.getLong("Seen")));
        }
        while (visionMemory.size() > VISION_MEMORY_LIMIT) {
            Iterator<Long> oldest = visionMemory.keySet().iterator();
            if (!oldest.hasNext()) break;
            oldest.next();
            oldest.remove();
        }
        this.entityData.set(DATA_VISION_BLOCKS, "");
        this.entityData.set(DATA_VISION_MEMORY, "");
        this.entityData.set(DATA_VISION_CELLS, "");
    }


    private InteractionResult tryStoreOrEatItem(Player player, ItemStack held) {
        if (held.isEmpty()) return InteractionResult.PASS;
        if (held.getItem() instanceof ArmorItem armor) {
            int slot = switch (armor.getType()) {
                case HELMET -> 0;
                case CHESTPLATE -> 1;
                case LEGGINGS -> 2;
                case BOOTS -> 3;
            };
            if (!companionInventory.getItem(36 + slot).isEmpty()) {
                player.displayClientMessage(Component.literal("Этот слот экипировки Алисы уже занят."), true);
                return InteractionResult.CONSUME;
            }
            ItemStack one=held.copy(); one.setCount(1); companionInventory.setItem(36 + slot,one);
            held.shrink(1);
            player.displayClientMessage(Component.literal("Аля убрала броню в свой слот экипировки."),true);
            return InteractionResult.CONSUME;
        }
        if (held.isEdible() && this.getHealth() < this.getMaxHealth()) {
            net.minecraft.world.food.FoodProperties food = held.getFoodProperties(this);
            if (food == null) return InteractionResult.PASS;
            this.heal(Math.max(1.0F, food.getNutrition()));
            if (!player.getAbilities().instabuild) held.shrink(1);
            player.displayClientMessage(Component.literal("Аля съела угощение."), true);
            return InteractionResult.CONSUME;
        }
        // If Alice is already at full health, keep the food as an inventory item instead of rejecting it.
        // Обычный ПКМ передаёт один предмет, Shift + ПКМ — всю стопку.
        // В творческом режиме предмет также действительно переносится, а не копируется.
        int requestedCount = player.isShiftKeyDown() ? held.getCount() : 1;
        ItemStack transfer = held.copy();
        transfer.setCount(requestedCount);
        ItemStack remainder = companionInventory.addItem(transfer);
        int acceptedCount = requestedCount - remainder.getCount();

        if (acceptedCount <= 0) {
            player.displayClientMessage(Component.literal("У Алисы нет свободного места в инвентаре."), true);
            return InteractionResult.CONSUME;
        }

        held.shrink(acceptedCount);
        if (!remainder.isEmpty()) {
            player.displayClientMessage(Component.literal("Аля забрала " + acceptedCount
                + " предмет(ов). Остальное не поместилось и осталось у тебя."), true);
        } else {
            player.displayClientMessage(Component.literal(player.isShiftKeyDown()
                ? "Аля забрала всю стопку предметов." : "Аля убрала предмет в свой инвентарь."), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.level().isClientSide) return InteractionResult.SUCCESS;

        ItemStack held = player.getItemInHand(hand);
        if (this.isOwnedBy(player) && held.is(ModItems.WAYPOINT_POINTER.get())) {
            player.getPersistentData().putUUID("AlisaWaypointSelection", this.getUUID());
            player.displayClientMessage(Component.literal(
                "Аля выбрана. Теперь нажми ПКМ указателем по блоку, чтобы задать конечную точку."), true);
            return InteractionResult.CONSUME;
        }
        if (this.isOwnedBy(player)) {
            if (player.isShiftKeyDown() && held.isEmpty()) {
                player.displayClientMessage(Component.literal("Отношения с Алей: "
                    + getRelationshipPoints() + "/99 — " + getRelationshipStatus()), true);
                if (questType == QUEST_NONE) startQuest(player, true);
                else showQuestStatus(player);
                return InteractionResult.CONSUME;
            }

            InteractionResult questResult = tryProgressQuest(player, held);
            if (questResult.consumesAction()) return questResult;

            InteractionResult giftResult = tryAcceptGift(player, held);
            if (giftResult.consumesAction()) return giftResult;

            InteractionResult transferResult = tryStoreOrEatItem(player, held);
            if (transferResult.consumesAction()) return transferResult;

            if (held.isEmpty()) {
                player.displayClientMessage(Component.literal("Аля: «Мне приятно, что ты уделяешь мне внимание!»"), true);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }

        if (!this.isTame() && (held.is(Items.COOKIE) || held.is(Items.SWEET_BERRIES)
            || held.is(ModItems.CHOCOLATE.get()) || held.is(ModItems.SODA.get()))) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            this.tame(player);
            this.setOrderedToSit(false);
            this.navigation.stop();
            this.level().broadcastEntityEvent(this, (byte) 7);
            lastQuestOfferTime = this.level().getGameTime();
            player.displayClientMessage(Component.literal("Аля доверилась тебе! Теперь она будет твоим компаньоном."), true);
            return InteractionResult.CONSUME;
        }

        if (!this.isTame()) {
            player.displayClientMessage(Component.literal("Аля пока не знает тебя. Попробуй угостить её печеньем, сладкими ягодами, шоколадом или газировкой."), true);
        }
        return InteractionResult.PASS;
    }
}
