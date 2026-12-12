package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.registry.KLParticles;
import yesman.epicfight.api.ex_cap.provider.ProviderConditional;
import yesman.epicfight.registry.deferred.ProviderConditionalRegister;
import yesman.epicfight.registry.deferred.holders.DeferredConditional;
import yesman.epicfight.gameasset.ColliderPreset;
import yesman.epicfight.registry.deferred.ItemPresetRegister;
import yesman.epicfight.registry.deferred.holders.DeferredMoveset;
import yesman.epicfight.registry.deferred.holders.DeferredWeapon;
import yesman.epicfight.registry.entries.EpicFightProviderConditionals;
import yesman.epicfight.registry.entries.EpicFightSounds;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

/**
 * Weapon capability presets. Items are bound to them by data/katanaslendarias/capabilities/weapons/*.json
 * ("type": "katanaslendarias:&lt;preset&gt;").
 */
public final class KLWeapons {
    public static final ItemPresetRegister PRESETS = ItemPresetRegister.create(KatanasLendarias.MODID);

    public static final ProviderConditionalRegister CONDITIONALS = ProviderConditionalRegister.create(KatanasLendarias.MODID);
    /** the blade is in its scabbard: samurai stance and iai draw */
    public static final DeferredConditional SHEATHED = CONDITIONALS.registerConditional("katana_sheathed",
        () -> ProviderConditional.createCustom(CapabilityItem.Styles.SHEATH, patch -> Samurai.sheathed(patch.getOriginal()), false));

    public static final DeferredWeapon AURUM = PRESETS.registerWeapon("aurum_katana", () -> katana(KLMovesets.AURUM, KLMovesets.SHEATHED.get(Theme.AURUM), 1.0F));
    public static final DeferredWeapon CRIMSON = PRESETS.registerWeapon("crimson_katana", () -> katana(KLMovesets.CRIMSON, KLMovesets.SHEATHED.get(Theme.CRIMSON), 0.8F));
    public static final DeferredWeapon STORM = PRESETS.registerWeapon("storm_katana", () -> katana(KLMovesets.STORM, KLMovesets.SHEATHED.get(Theme.STORM), 0.6F));
    public static final DeferredWeapon VOID = PRESETS.registerWeapon("void_katana", () -> katana(KLMovesets.VOID, KLMovesets.SHEATHED.get(Theme.VOID), 1.0F));
    public static final DeferredWeapon PURPLE = PRESETS.registerWeapon("purple_katana", () -> katana(KLMovesets.PURPLE, KLMovesets.SHEATHED.get(Theme.PURPLE), 1.0F));
    public static final DeferredWeapon FROST = PRESETS.registerWeapon("frost_katana", () -> katana(KLMovesets.FROST, KLMovesets.SHEATHED.get(Theme.FROST), 1.0F));
    public static final DeferredWeapon INFERNO = PRESETS.registerWeapon("inferno_katana", () -> katana(KLMovesets.INFERNO, KLMovesets.SHEATHED.get(Theme.INFERNO), 1.2F));
    public static final DeferredWeapon SILENT = PRESETS.registerWeapon("silent_katana", () -> katana(KLMovesets.SILENT, KLMovesets.SHEATHED.get(Theme.SILENT), 1.0F));
    public static final DeferredWeapon GRAVITY = PRESETS.registerWeapon("gravity_katana", () -> katana(KLMovesets.GRAVITY, KLMovesets.SHEATHED.get(Theme.GRAVITY), 1.0F));
    public static final DeferredWeapon TERRA = PRESETS.registerWeapon("terra_katana", () -> katana(KLMovesets.TERRA, KLMovesets.SHEATHED.get(Theme.TERRA), 1.4F));
    public static final DeferredWeapon DOMINION = PRESETS.registerWeapon("dominion_katana", () -> katana(KLMovesets.DOMINION, KLMovesets.SHEATHED.get(Theme.DOMINION), 1.0F));
    public static final DeferredWeapon WIND = PRESETS.registerWeapon("wind_katana", () -> katana(KLMovesets.WIND, KLMovesets.SHEATHED.get(Theme.WIND), 0.8F));
    public static final DeferredWeapon TIDE = PRESETS.registerWeapon("tide_katana", () -> katana(KLMovesets.TIDE, KLMovesets.SHEATHED.get(Theme.TIDE), 1.0F));
    public static final DeferredWeapon TITAN = PRESETS.registerWeapon("titan_katana", () -> katana(KLMovesets.TITAN, KLMovesets.SHEATHED.get(Theme.TITAN), 1.5F));
    public static final DeferredWeapon SHADOW = PRESETS.registerWeapon("shadow_katana", () -> katana(KLMovesets.SHADOW, KLMovesets.SHEATHED.get(Theme.SHADOW), 0.8F));
    public static final DeferredWeapon NATURE = PRESETS.registerWeapon("nature_katana", () -> katana(KLMovesets.NATURE, KLMovesets.SHEATHED.get(Theme.NATURE), 1.0F));
    public static final DeferredWeapon DRAGON = PRESETS.registerWeapon("dragon_katana", () -> katana(KLMovesets.DRAGON, KLMovesets.SHEATHED.get(Theme.DRAGON), 1.3F));
    public static final DeferredWeapon CRYSTAL = PRESETS.registerWeapon("crystal_katana", () -> katana(KLMovesets.CRYSTAL, KLMovesets.SHEATHED.get(Theme.CRYSTAL), 1.0F));
    public static final DeferredWeapon VENOM = PRESETS.registerWeapon("venom_katana", () -> katana(KLMovesets.VENOM, KLMovesets.SHEATHED.get(Theme.VENOM), 0.8F));
    public static final DeferredWeapon LUNAR = PRESETS.registerWeapon("lunar_katana", () -> katana(KLMovesets.LUNAR, KLMovesets.SHEATHED.get(Theme.LUNAR), 1.2F));
    public static final DeferredWeapon ATOMIC = PRESETS.registerWeapon("atomic_katana", () -> katana(KLMovesets.ATOMIC, KLMovesets.SHEATHED.get(Theme.ATOMIC), 1.2F));

    private static WeaponCapability.Builder katana(DeferredMoveset moveset, DeferredMoveset sheathed, float impact) {
        return WeaponCapability.builder()
            .category(CapabilityItem.WeaponCategories.UCHIGATANA)
            .hitSound(EpicFightSounds.BLADE_HIT)
            .swingSound(EpicFightSounds.WHOOSH_SHARP)
            .collider(ColliderPreset.UCHIGATANA)
            .hitParticle(KLParticles.HIT)
            .canBePlacedOffhand(false)
            .reach(0.4F)
            .setTierValues(12.0, 0.0, impact, 0.0)
            .addMoveset(CapabilityItem.Styles.TWO_HAND, moveset)
            .addMoveset(CapabilityItem.Styles.SHEATH, sheathed)
            .addConditionals(SHEATHED, EpicFightProviderConditionals.DEFAULT_2H_WIELD_STYLE);
    }

    private KLWeapons() {
    }
}
