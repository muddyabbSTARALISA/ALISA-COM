package com.alisa.companion.registry;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.item.BouquetPaperItem;
import com.alisa.companion.item.FlowerBouquetItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import com.alisa.companion.entity.AlisaEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AlisaCompanion.MOD_ID);

    public static final RegistryObject<Item> ALISA_SPAWN_EGG = ITEMS.register("alisa_spawn_egg",
        () -> new ForgeSpawnEggItem(ModEntities.ALISA, 0x171719, 0x42A69B, new Item.Properties()));

    public static final RegistryObject<Item> CHOCOLATE = ITEMS.register("chocolate",
        () -> new Item(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> SODA = ITEMS.register("soda",
        () -> new Item(new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> BEAUTIFUL_PAPER = ITEMS.register("beautiful_paper",
        () -> new BouquetPaperItem(false));

    public static final RegistryObject<Item> UNFINISHED_BOUQUET = ITEMS.register("unfinished_bouquet",
        () -> new BouquetPaperItem(true));

    public static final RegistryObject<Item> FLOWER_BOUQUET = ITEMS.register("flower_bouquet",
        FlowerBouquetItem::new);

    public static final RegistryObject<Item> WAYPOINT_POINTER = ITEMS.register("waypoint_pointer",
        () -> new Item(new Item.Properties().stacksTo(1)) {
            @Override
            public InteractionResult useOn(UseOnContext context) {
                if (context.getPlayer() == null) return InteractionResult.PASS;
                if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;

                var player = context.getPlayer();
                var data = player.getPersistentData();
                if (!data.hasUUID("AlisaWaypointSelection")) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Сначала нажми ПКМ этим указателем по своей Але."), true);
                    return InteractionResult.CONSUME;
                }

                java.util.UUID selectedId = data.getUUID("AlisaWaypointSelection");
                if (!(context.getLevel() instanceof ServerLevel serverLevel)
                    || !(serverLevel.getEntity(selectedId) instanceof AlisaEntity alisa)
                    || !alisa.isOwnedBy(player)) {
                    data.remove("AlisaWaypointSelection");
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Выбранная Аля больше недоступна. Выбери её указателем заново."), true);
                    return InteractionResult.CONSUME;
                }

                BlockPos destination = context.getClickedPos().above();
                if (!serverLevel.getBlockState(destination).getCollisionShape(serverLevel, destination).isEmpty()
                    || !serverLevel.getBlockState(destination.above()).getCollisionShape(serverLevel, destination.above()).isEmpty()) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Эта точка занята. Укажи свободное место над блоком."), true);
                    return InteractionResult.CONSUME;
                }

                alisa.setTestWaypoint(destination);
                // Keep the selected companion linked to the pointer so Shift + left-click
                // on any block can cancel this waypoint before it is reached.
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "Конечная точка Алисы установлена: " + destination.getX() + ", "
                    + destination.getY() + ", " + destination.getZ()), false);
                return InteractionResult.CONSUME;
            }
        });

    public static final RegistryObject<Item> DISPLAYATOR = ITEMS.register("displayator",
        () -> new Item(new Item.Properties().stacksTo(1)));

    private ModItems() { }
}