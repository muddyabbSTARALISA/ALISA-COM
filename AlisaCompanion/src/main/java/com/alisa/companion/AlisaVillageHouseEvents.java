package com.alisa.companion;

import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.registry.ModEntities;
import com.alisa.companion.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Creates one small Alisa house in the first village a player visits in a world.
 * The generated flag is stored in overworld SavedData, so it survives restarts
 * and is shared by every player on the server.
 */
@Mod.EventBusSubscriber(modid = AlisaCompanion.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AlisaVillageHouseEvents {
    private static final String DATA_NAME = "alisacompanion_first_village_house";
    private static final int CHECK_INTERVAL = 20;
    private static final int HOUSE_RADIUS = 3;

    private AlisaVillageHouseEvents() { }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player player = event.player;
        if (player.isSpectator() || player.tickCount % CHECK_INTERVAL != 0) return;
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;

        VillageHouseData data = VillageHouseData.get(level);
        if (data.generated || (data.lastAttempt != Long.MIN_VALUE\n            && level.getGameTime() - data.lastAttempt < 100L)) return;

        // ServerLevel.isVillage uses the world's village POI distance tracker.
        // This runs only when a player actually reaches a loaded village.
        if (!level.isVillage(player.blockPosition())) return;

        data.lastAttempt = level.getGameTime();
        data.setDirty();

        BlockPos site = findBuildSite(level, player.blockPosition());
        if (site == null) return;

        buildHouse(level, site);
        spawnAlisa(level, site);
        data.generated = true;
        data.housePosition = site.asLong();
        data.setDirty();

        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
            "Ты нашёл необычный дом в деревне. Внутри тебя ждёт Аля."), false);
    }

    private static BlockPos findBuildSite(ServerLevel level, BlockPos villagePosition) {
        // Search the outer ring first so the house is near the village, but not
        // placed directly on top of the player or the village's central path.
        for (int radius = 9; radius <= 23; radius += 2) {
            for (int dx = -radius; dx <= radius; dx += 2) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = villagePosition.getX() + dx;
                    int z = villagePosition.getZ() + dz;
                    BlockPos column = new BlockPos(x, 0, z);
                    int baseY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

                    // The whole footprint must be inside the village influence.
                    BlockPos candidate = new BlockPos(x, baseY, z);
                    if (!level.isVillage(candidate)) continue;
                    if (isSuitableSite(level, candidate)) return candidate;
                }
            }
        }
        return null;
    }

    private static boolean isSuitableSite(ServerLevel level, BlockPos base) {
        int lowestGround = Integer.MAX_VALUE;
        int highestGround = Integer.MIN_VALUE;

        for (int dx = -HOUSE_RADIUS; dx <= HOUSE_RADIUS; dx++) {
            for (int dz = -HOUSE_RADIUS; dz <= HOUSE_RADIUS; dz++) {
                int x = base.getX() + dx;
                int z = base.getZ() + dz;
                int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                lowestGround = Math.min(lowestGround, groundY);
                highestGround = Math.max(highestGround, groundY);

                BlockPos ground = new BlockPos(x, groundY - 1, z);
                BlockState groundState = level.getBlockState(ground);
                if (!groundState.isFaceSturdy(level, ground, Direction.UP)
                    || !groundState.getFluidState().isEmpty()) return false;
            }
        }

        // Allow a gentle slope; a small cobblestone foundation levels it safely.
        if (highestGround != base.getY() || highestGround - lowestGround > 2) return false;

        for (int dx = -HOUSE_RADIUS; dx <= HOUSE_RADIUS; dx++) {
            for (int dz = -HOUSE_RADIUS; dz <= HOUSE_RADIUS; dz++) {
                for (int dy = 1; dy <= 6; dy++) {
                    BlockPos check = base.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(check);
                    if (!state.isAir() && !state.canBeReplaced()) return false;
                    if (level.getBlockEntity(check) != null) return false;
                }
            }
        }
        return true;
    }

    private static void buildHouse(ServerLevel level, BlockPos base) {
        int x0 = base.getX();
        int y0 = base.getY();
        int z0 = base.getZ();

        // Level the footprint and make a sturdy cobblestone floor.
        for (int dx = -HOUSE_RADIUS; dx <= HOUSE_RADIUS; dx++) {
            for (int dz = -HOUSE_RADIUS; dz <= HOUSE_RADIUS; dz++) {
                int x = x0 + dx;
                int z = z0 + dz;
                int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (int fillY = groundY; fillY < y0; fillY++) {
                    set(level, new BlockPos(x, fillY, z), Blocks.COBBLESTONE.defaultBlockState());
                }
                set(level, new BlockPos(x, y0, z), Blocks.COBBLESTONE.defaultBlockState());
            }
        }

        // Spruce-plank walls with log corners, in the style of a compact village house.
        for (int dy = 1; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.abs(dx) != 3 && Math.abs(dz) != 3) continue;
                    BlockPos wall = base.offset(dx, dy, dz);
                    boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                    set(level, wall, (corner ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_PLANKS).defaultBlockState());
                }
            }
        }

        // Front entrance opening and its iron door.
        BlockPos doorPos = base.offset(0, 1, -3);
        set(level, doorPos, Blocks.AIR.defaultBlockState());
        set(level, doorPos.above(), Blocks.AIR.defaultBlockState());
        BlockState doorLower = Blocks.IRON_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING, Direction.NORTH)
            .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
            .setValue(DoorBlock.OPEN, false)
            .setValue(DoorBlock.POWERED, false)
            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        set(level, doorPos, doorLower);
        set(level, doorPos.above(), doorLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));

        // Glass windows on both long walls.
        for (int dz : new int[] {-1, 1}) {
            set(level, base.offset(-3, 2, dz), Blocks.GLASS_PANE.defaultBlockState());
            set(level, base.offset(3, 2, dz), Blocks.GLASS_PANE.defaultBlockState());
        }
        set(level, base.offset(-1, 2, 3), Blocks.GLASS_PANE.defaultBlockState());
        set(level, base.offset(1, 2, 3), Blocks.GLASS_PANE.defaultBlockState());

        // Small gable ends and a pitched spruce roof.
        for (int dx = -2; dx <= 2; dx++) {
            set(level, base.offset(dx, 4, -3), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(level, base.offset(dx, 4, 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        for (int dx = -1; dx <= 1; dx++) {
            set(level, base.offset(dx, 5, -3), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(level, base.offset(dx, 5, 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        set(level, base.offset(0, 6, -3), Blocks.SPRUCE_PLANKS.defaultBlockState());
        set(level, base.offset(0, 6, 3), Blocks.SPRUCE_PLANKS.defaultBlockState());

        for (int dz = -3; dz <= 3; dz++) {
            set(level, base.offset(-3, 4, dz), roofStair(Direction.WEST));
            set(level, base.offset(-2, 5, dz), roofStair(Direction.WEST));
            set(level, base.offset(2, 5, dz), roofStair(Direction.EAST));
            set(level, base.offset(3, 4, dz), roofStair(Direction.EAST));
            for (int dx = -1; dx <= 1; dx++) {
                set(level, base.offset(dx, 6, dz), Blocks.SPRUCE_SLAB.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.TOP));
            }
        }

        // Buttons on both sides of the iron door make it usable from inside and outside.
        BlockPos buttonMount = base.offset(1, 2, -3);
        set(level, buttonMount, Blocks.SPRUCE_PLANKS.defaultBlockState());
        set(level, buttonMount.offset(0, 0, -1), wallButton(Direction.NORTH));
        set(level, buttonMount.offset(0, 0, 1), wallButton(Direction.SOUTH));

        // A small cobblestone step in front of the entrance.
        set(level, base.offset(0, 0, -4), Blocks.COBBLESTONE_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, Direction.NORTH)
            .setValue(StairBlock.HALF, Half.BOTTOM));

        // Chest with modest starter food and blacksmith-style supplies.
        BlockPos chestPos = base.offset(2, 1, 2);
        set(level, chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.BREAD, 6));
            chest.setItem(1, new ItemStack(Items.COOKIE, 6));
            chest.setItem(2, new ItemStack(Items.SWEET_BERRIES, 8));
            chest.setItem(3, new ItemStack(ModItems.CHOCOLATE.get(), 2));
            chest.setItem(4, new ItemStack(ModItems.SODA.get(), 2));
            chest.setItem(5, new ItemStack(Items.IRON_INGOT, 8));
            chest.setItem(6, new ItemStack(Items.COAL, 8));
            chest.setItem(7, new ItemStack(Items.SMITHING_TABLE, 1));
            chest.setChanged();
        }
    }

    private static BlockState roofStair(Direction facing) {
        return Blocks.SPRUCE_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, facing)
            .setValue(StairBlock.HALF, Half.BOTTOM);
    }

    private static BlockState wallButton(Direction facing) {
        return Blocks.STONE_BUTTON.defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL)
            .setValue(ButtonBlock.FACING, facing);
    }

    private static void spawnAlisa(ServerLevel level, BlockPos base) {
        AlisaEntity alisa = ModEntities.ALISA.get().create(level);
        if (alisa == null) return;
        alisa.moveTo(base.getX() + 0.5D, base.getY() + 1.0D, base.getZ() + 1.0D, 180.0F, 0.0F);
        alisa.setOrderedToSit(true);
        alisa.setPersistenceRequired();
        level.addFreshEntity(alisa);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 3);
    }

    private static final class VillageHouseData extends SavedData {
        private boolean generated;
        private long lastAttempt = Long.MIN_VALUE;
        private long housePosition;

        private static VillageHouseData get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(
                VillageHouseData::load, VillageHouseData::new, DATA_NAME);
        }

        private static VillageHouseData load(CompoundTag tag) {
            VillageHouseData data = new VillageHouseData();
            data.generated = tag.getBoolean("Generated");
            data.lastAttempt = tag.contains("LastAttempt") ? tag.getLong("LastAttempt") : Long.MIN_VALUE;
            data.housePosition = tag.getLong("HousePosition");
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("Generated", generated);
            tag.putLong("LastAttempt", lastAttempt);
            tag.putLong("HousePosition", housePosition);
            return tag;
        }
    }
}
