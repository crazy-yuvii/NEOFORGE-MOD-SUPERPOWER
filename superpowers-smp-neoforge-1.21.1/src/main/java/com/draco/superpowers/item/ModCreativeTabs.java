package com.draco.superpowers.item;

import com.draco.superpowers.SuperpowersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SuperpowersMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.superpowerssmp.main"))
            .icon(() -> new ItemStack(ModItems.FLIGHT_ORB.get()))
            .displayItems((params, out) -> {
                out.accept(ModItems.FLIGHT_ORB.get());
                out.accept(ModItems.SPEED_ORB.get());
                out.accept(ModItems.STRENGTH_ORB.get());
                out.accept(ModItems.ELEMENTAL_ORB.get());
                out.accept(ModItems.PHASING_ORB.get());
                out.accept(ModItems.JEAN_GREY_ORB.get());
                out.accept(ModItems.METEOR_DESIGNATOR.get());
                out.accept(ModItems.POWER_EXTRACTOR.get());
                out.accept(ModItems.NULLIFIER_BOMB.get());
            })
            .build()
    );
}
