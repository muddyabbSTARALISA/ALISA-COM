package com.alisa.companion.registry;

import com.alisa.companion.AlisaCompanion;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AlisaCompanion.MOD_ID);

    public static final RegistryObject<CreativeModeTab> KAWAII_KAIWAI = TABS.register("kawaii_kaiwai",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.alisacompanion.kawaii_kaiwai"))
            .icon(() -> new ItemStack(ModItems.ALISA_SPAWN_EGG.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModItems.ALISA_SPAWN_EGG.get());
                output.accept(ModItems.CHOCOLATE.get());
                output.accept(ModItems.SODA.get());
                output.accept(ModItems.BEAUTIFUL_PAPER.get());
                output.accept(ModItems.FLOWER_BOUQUET.get());
                output.accept(ModItems.WAYPOINT_POINTER.get());
                output.accept(ModItems.DISPLAYATOR.get());
            })
            .build());

    private ModCreativeTabs() { }
}
