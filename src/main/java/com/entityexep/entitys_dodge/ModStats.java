package com.entityexep.entitys_dodge;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModStats {
    private ModStats() {
    }

    public static final DeferredRegister<ResourceLocation> CUSTOM_STATS =
            DeferredRegister.create(Registries.CUSTOM_STAT, EntitysDodge.MODID);

    public static final Supplier<ResourceLocation> DASHES_PERFORMED = register("dashes_performed");
    public static final Supplier<ResourceLocation> PERFECT_DODGES = register("perfect_dodges");

    private static Supplier<ResourceLocation> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, name);
        return CUSTOM_STATS.register(name, () -> id);
    }

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Stats.CUSTOM.get(DASHES_PERFORMED.get(), StatFormatter.DEFAULT);
            Stats.CUSTOM.get(PERFECT_DODGES.get(), StatFormatter.DEFAULT);
        });
    }
}