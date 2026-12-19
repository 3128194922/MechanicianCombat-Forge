package com.mechaniciancombat.registry;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.entity.BoltProjectileEntity;
import com.mechaniciancombat.entity.BulletEntity;
import com.mechaniciancombat.entity.MoltenTridentEntity;
import com.mechaniciancombat.entity.WindChargeEntity;
import com.mechaniciancombat.screen.AmmoStorageScreenHandler;
import com.mechaniciancombat.screen.BackpackModificationTableScreenHandler;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Lookup facade kept for existing Forge-port tests; registration lives in TkGunServer. */
public final class ModRegistries {
    public static final RegistryObject<Block> ARMOR_DRESSING_STATION_BLOCK = block("armor_dressing_station");
    public static final RegistryObject<BlockItem> ARMOR_DRESSING_STATION_ITEM = item("armor_dressing_station");
    public static final RegistryObject<BlockEntityType<com.mechaniciancombat.block.ArmorDressingStationBlockEntity>>
            ARMOR_DRESSING_STATION_ENTITY = blockEntity("armor_dressing_station");
    public static final RegistryObject<MenuType<BackpackModificationTableScreenHandler>>
            BACKPACK_TABLE_MENU = menu("backpack_modification_table");
    public static final RegistryObject<MenuType<com.mechaniciancombat.screen.ArmorModificationTableScreenHandler>>
            ARMOR_TABLE_MENU = menu("armor_modification_table");
    public static final RegistryObject<MenuType<com.mechaniciancombat.screen.RecipeEditorScreenHandler>>
            RECIPE_EDITOR_MENU = menu("recipe_editor");
    public static final RegistryObject<MenuType<AmmoStorageScreenHandler>> AMMO_MENU = menu("ammo_storage");
    public static final RegistryObject<MenuType<com.mechaniciancombat.screen.EquipmentModificationScreenHandler>>
            EQUIPMENT_MODIFICATION_MENU = menu("equipment_modification");

    public static final RegistryObject<Item> BACKPACK_CORE = item("backpack_core");
    public static final RegistryObject<Item> PORTABLE_LAUNCHER = item("portable_launcher");
    public static final RegistryObject<Item> AUTO_PORTABLE_LAUNCHER = item("auto_portable_launcher");
    public static final RegistryObject<Item> SUMMON_ANTENNA = item("summon_antenna");
    public static final RegistryObject<Item> WAR_BANNER_ITEM = item("war_banner");
    public static final RegistryObject<Item> JUMP_BACKPACK_THRUSTER = item("jump_backpack_thruster");
    public static final RegistryObject<Item> MISSILE_BOX = item("missile_box");
    public static final RegistryObject<Item> GOLEM_DISPATCH_CAPSULE = item("golem_dispatch_capsule");
    public static final RegistryObject<Item> FORTRESS_DISPATCH_CAPSULE = item("fortress_dispatch_capsule");
    public static final RegistryObject<Item> UNDYING_TOTEM_PART = item("undying_totem");
    public static final RegistryObject<Item> PAULDRON_LEFT = item("pauldorn_left");
    public static final RegistryObject<Item> SOUL_CHAIN = item("soul_chain");
    public static final RegistryObject<Item> SOUL_ANCHOR_PART = item("soul_anchor");
    public static final RegistryObject<Item> BOOT_THRUSTER_PART = item("boot_thruster");
    public static final RegistryObject<Item> HUNTER_SPEAR = item("mechanician_hunter_spear");
    public static final RegistryObject<Item> BACKPACK_COOLDOWN_RESET = item("backpack_cooldown_reset");
    public static final RegistryObject<Item> ENTITY_REMOVAL_TOOL = item("entity_removal_tool");

    public static final RegistryObject<Item> MECHANICIAN_UNDERSUIT = item("mechanician_undersuit");
    public static final RegistryObject<Item> BINDER_UNDERSUIT = item("binder_undersuit");
    public static final RegistryObject<Item> STRIDER_UNDERSUIT = item("strider_undersuit");
    public static final RegistryObject<Item> GUNNER_UNDERSUIT = item("gunner_undersuit");
    public static final RegistryObject<Item> HERALD_UNDERSUIT = item("herald_undersuit");
    public static final RegistryObject<Item> MECHANICIAN_CHESTPLATE = item("mechanician_chestplate");
    public static final RegistryObject<Item> MECHANICIAN_LEGGINGS = item("mechanician_leggings");
    public static final RegistryObject<Item> MECHANICIAN_BOOTS = item("mechanician_boots");

    public static final RegistryObject<Item> BOWGUN = item("bowgun");
    public static final RegistryObject<Item> ABYSSAL_ANCIENT_CANNON = item("abyssal_ancient_cannon");
    public static final RegistryObject<Item> VERITAS_ET_JUSTITIA = item("veritas_et_justitia");
    public static final RegistryObject<Item> KINETIC_SWORD = item("kinetic_sword");
    public static final RegistryObject<Item> THUNDER_HAMMER = item("thunder_hammer");
    public static final RegistryObject<Item> SOUL_ANCHOR_FPA_MODEL = item("soul_anchor_fpa_model");
    public static final RegistryObject<Item> KINETIC_SWORD_FPA_MODEL = item("kinetic_sword_fpa_model");
    public static final RegistryObject<Item> THUNDER_HAMMER_FPA_MODEL = item("thunder_hammer_fpa_model");
    public static final RegistryObject<Item> WAR_BANNER_FPA_MODEL = item("war_banner_fpa_model");
    public static final RegistryObject<Item> HUNTER_ANCHOR_FPA_MODEL = item("hunter_anchor_fpa_model");
    public static final RegistryObject<Item> PORTABLE_TURRET_FPA_MODEL = item("portable_turret_fpa_model");
    public static final RegistryObject<Item> AUTO_TURRET_FPA_MODEL = item("auto_turret_fpa_model");
    public static final RegistryObject<Item> SOUL_ANCHOR_PROJECTILE_MODEL = item("soul_anchor_projectile_model");
    public static final RegistryObject<Item> BOLT = item("bolt");
    public static final RegistryObject<Item> WIND_CHARGE = item("wind_charge");
    public static final RegistryObject<Item> TAB_ICON = item("tab_icon");
    public static final RegistryObject<Item> INFUSED_LEATHER = item("infused_leather");
    public static final RegistryObject<Item> HEAVY_CORE = item("heavy_core");
    public static final RegistryObject<Item> ROSE_ALLOY_CYCLE_BATTERY = item("rose_alloy_cycle_battery");
    public static final RegistryObject<Item> ROSE_QUARTZ_SOLUTION = item("rose_quartz_solution");
    public static final RegistryObject<Item> ARCANE_ALLOY = item("arcane_alloy");
    public static final RegistryObject<Block> ARCANE_ALLOY_BLOCK = block("arcane_alloy_block");
    public static final RegistryObject<BlockItem> ARCANE_ALLOY_BLOCK_ITEM = item("arcane_alloy_block");

    public static final RegistryObject<Item> COMBAT_BACKPACK = item("combat_backpack");
    public static final List<RegistryObject<Item>> COMBAT_BACKPACKS = List.of(COMBAT_BACKPACK);
    public static final List<RegistryObject<Item>> BULLETS = List.of(
            item("cutting_bolt"), item("sculk_bolt"), item("explosive_bolt"),
            item("rose_quartz_bolt"), item("armor_piercing_bolt"));

    public static final RegistryObject<CreativeModeTab> MAIN_TAB =
            RegistryObject.create(TkGun.id("main"), Registries.CREATIVE_MODE_TAB, TkGun.MOD_ID);

    public static final RegistryObject<EntityType<BoltProjectileEntity>> BOLT_ENTITY =
            entity("bolt_projectile");
    public static final RegistryObject<EntityType<BulletEntity>> BULLET_ENTITY = entity("bullet");
    public static final RegistryObject<EntityType<MoltenTridentEntity>> MOLTEN_TRIDENT_ENTITY =
            entity("molten_trident");
    public static final RegistryObject<EntityType<WindChargeEntity>> WIND_CHARGE_ENTITY =
            entity("wind_charge");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.WarBannerEntity>> WAR_BANNER_ENTITY =
            entity("war_banner");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.HunterTurretEntity>> HUNTER_TURRET_ENTITY =
            entity("hunter_turret");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.HunterSpearReturnEntity>> HUNTER_SPEAR_RETURN_ENTITY =
            entity("hunter_spear_return");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.SoulAnchorEntity>> SOUL_ANCHOR_ENTITY =
            entity("soul_anchor_projectile");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.SteelArrowImpactEntity>> STEEL_ARROW_IMPACT_ENTITY =
            entity("steel_arrow_impact");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.FortressDropPodEntity>> FORTRESS_DROP_POD_ENTITY =
            entity("fortress_drop_pod");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.ArmorDressingPerformerEntity>> ARMOR_DRESSING_PERFORMER_ENTITY =
            entity("armor_dressing_performer");
    public static final RegistryObject<EntityType<com.mechaniciancombat.entity.MoltenGolemEntity>> MOLTEN_GOLEM =
            entity("molten_golem");

    public static final RegistryObject<SimpleParticleType> HEAT_VENT = particle("heat_vent");
    public static final RegistryObject<SimpleParticleType> ENERGY_CONVERGE = particle("energy_converge");
    public static final RegistryObject<SimpleParticleType> ENERGY_XPLO = particle("energy_xplo");
    public static final RegistryObject<SimpleParticleType> MUZZLE_GLOW = particle("muzzle_glow");
    public static final RegistryObject<SimpleParticleType> THRUSTER_GLOW = particle("thruster_glow");
    public static final RegistryObject<SimpleParticleType> CUTTING_EXPLO = particle("cutting_explo");
    public static final RegistryObject<SimpleParticleType> SONIC_BOOM = particle("sonic_boom");
    public static final RegistryObject<SimpleParticleType> THUNDER = particle("thunder");
    public static final RegistryObject<SimpleParticleType> THUNDER_BIG = particle("thunder_big");
    public static final RegistryObject<SimpleParticleType> THUNDER_BIG_CHARGE = particle("thunder_big_charge");
    public static final RegistryObject<SimpleParticleType> EX_LAUNCH_CONVERGE = particle("ex_launch_converge");
    public static final RegistryObject<SimpleParticleType> MORTAR_AIRBURST = particle("mortar_airburst");
    public static final RegistryObject<SimpleParticleType> GRAPESHOT_IMPACT = particle("grapeshot_impact");
    public static final RegistryObject<SimpleParticleType> ROSE_QUARTZ_IMPACT = particle("rose_quartz_explo");
    public static final RegistryObject<SimpleParticleType> ROSE_QUARTZ_TRAIL = particle("rose_quartz_trail");
    public static final RegistryObject<SimpleParticleType> WAR_BANNER_SPARK = particle("war_banner_spark");
    public static final RegistryObject<SimpleParticleType> SKILL_SPARK = particle("skill_spark");
    public static final RegistryObject<SimpleParticleType> FLASH = particle("flash");
    public static final RegistryObject<SimpleParticleType> GOLEM_ENERGY_CONVERGE = particle("golem_energy_converge");
    public static final RegistryObject<SimpleParticleType> GOLEM_ENERGY_CONVERGE_2 = particle("golem_energy_converge_2");
    public static final RegistryObject<SimpleParticleType> EXPLOSIVE_BOLT_IMPACT = particle("explosive_bolt_impact");
    public static final RegistryObject<SimpleParticleType> SLASH_HIT_1 = particle("slash_hit_1");
    public static final RegistryObject<SimpleParticleType> SLASH_HIT_2 = particle("slash_hit_2");
    public static final RegistryObject<SimpleParticleType> SLASH_HIT_3 = particle("slash_hit_3");
    public static final RegistryObject<SimpleParticleType> KILL_SPARK = particle("kill_spark");
    public static final RegistryObject<SimpleParticleType> KINETIC_SWORD_EX3_DUST_PILLAR =
            particle("kinetic_sword_ex3_dust_pillar");

    public static void register(IEventBus modBus) {
        // Registration is performed by upstream-compatible RegistryBridge listeners.
    }

    private static <T> RegistryObject<T> item(String id) {
        return typed(RegistryObject.create(TkGun.id(id), ForgeRegistries.ITEMS));
    }

    private static <T> RegistryObject<T> block(String id) {
        return typed(RegistryObject.create(TkGun.id(id), ForgeRegistries.BLOCKS));
    }

    private static <T> RegistryObject<T> menu(String id) {
        return typed(RegistryObject.create(TkGun.id(id), ForgeRegistries.MENU_TYPES));
    }

    private static <T> RegistryObject<T> blockEntity(String id) {
        return typed(RegistryObject.create(TkGun.id(id), ForgeRegistries.BLOCK_ENTITY_TYPES));
    }

    private static <T> RegistryObject<T> entity(String id) {
        return typed(RegistryObject.create(TkGun.id(id), ForgeRegistries.ENTITY_TYPES));
    }

    private static RegistryObject<SimpleParticleType> particle(String id) {
        return RegistryObject.create(TkGun.id(id), ForgeRegistries.PARTICLE_TYPES);
    }

    @SuppressWarnings("unchecked")
    private static <T> RegistryObject<T> typed(RegistryObject<?> object) {
        return (RegistryObject<T>) object;
    }

    private static RegistryObject<SoundEvent> sound(String id) {
        return RegistryObject.create(TkGun.id(id), ForgeRegistries.SOUND_EVENTS);
    }

    private ModRegistries() {
    }
}
