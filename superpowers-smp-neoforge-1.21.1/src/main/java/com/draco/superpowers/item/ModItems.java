package com.draco.superpowers.item;

import com.draco.superpowers.SuperpowersMod;
import com.draco.superpowers.power.PowerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SuperpowersMod.MOD_ID);

    public static final DeferredItem<PowerOrbItem> FLIGHT_ORB =
        ITEMS.register("flight_orb", () -> new PowerOrbItem(PowerType.FLIGHT, orbProps()));
    public static final DeferredItem<PowerOrbItem> SPEED_ORB =
        ITEMS.register("speed_orb", () -> new PowerOrbItem(PowerType.SPEED, orbProps()));
    public static final DeferredItem<PowerOrbItem> STRENGTH_ORB =
        ITEMS.register("strength_orb", () -> new PowerOrbItem(PowerType.STRENGTH, orbProps()));
    public static final DeferredItem<PowerOrbItem> ELEMENTAL_ORB =
        ITEMS.register("elemental_orb", () -> new PowerOrbItem(PowerType.ELEMENTAL, orbProps()));
    public static final DeferredItem<PowerOrbItem> PHASING_ORB =
        ITEMS.register("phasing_orb", () -> new PowerOrbItem(PowerType.PHASING, orbProps()));
    public static final DeferredItem<PowerOrbItem> JEAN_GREY_ORB =
        ITEMS.register("jean_grey_orb", () -> new PowerOrbItem(PowerType.JEAN_GREY, orbProps()));

    public static final DeferredItem<PowerExtractorItem> POWER_EXTRACTOR =
        ITEMS.register("power_extractor", () -> new PowerExtractorItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final DeferredItem<MeteorDesignatorItem> METEOR_DESIGNATOR =
        ITEMS.register("meteor_designator", () -> new MeteorDesignatorItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredItem<NullifierBombItem> NULLIFIER_BOMB =
        ITEMS.register("nullifier_bomb", () -> new NullifierBombItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    private static Item.Properties orbProps() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant();
    }

    public static Item orbFor(PowerType power) {
        return switch (power) {
            case FLIGHT -> FLIGHT_ORB.get();
            case SPEED -> SPEED_ORB.get();
            case STRENGTH -> STRENGTH_ORB.get();
            case ELEMENTAL -> ELEMENTAL_ORB.get();
            case PHASING -> PHASING_ORB.get();
            case JEAN_GREY -> JEAN_GREY_ORB.get();
        };
    }
}
