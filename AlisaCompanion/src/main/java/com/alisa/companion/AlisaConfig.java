package com.alisa.companion;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Client-side preferences that should survive leaving and reopening a world. */
public final class AlisaConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.BooleanValue DISPLAY_PATH;
    private static final ForgeConfigSpec.BooleanValue DISPLAY_VISION;
    public static final ForgeConfigSpec SPEC;

    static {
        BUILDER.push("displayator");
        DISPLAY_PATH = BUILDER
            .comment("Whether the Displayator path overlay is enabled.")
            .define("showPath", true);
        DISPLAY_VISION = BUILDER
            .comment("Whether the Displayator vision overlay is enabled.")
            .define("showVision", true);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    private AlisaConfig() { }

    public static boolean isPathEnabled() {
        return DISPLAY_PATH.get();
    }

    public static boolean isVisionEnabled() {
        return DISPLAY_VISION.get();
    }

    public static void setPathEnabled(boolean enabled) {
        DISPLAY_PATH.set(enabled);
        save();
    }

    public static void setVisionEnabled(boolean enabled) {
        DISPLAY_VISION.set(enabled);
        save();
    }

    private static void save() {
        ModConfig config = ModLoadingContext.get().getActiveContainer().getConfig(ModConfig.Type.CLIENT);
        if (config != null) config.save();
    }
}
