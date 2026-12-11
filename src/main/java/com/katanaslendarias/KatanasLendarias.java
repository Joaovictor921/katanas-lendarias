package com.katanaslendarias;

import com.katanaslendarias.combat.KLAnimations;
import com.katanaslendarias.combat.KLMovesets;
import com.katanaslendarias.combat.KLSkills;
import com.katanaslendarias.combat.KLWeapons;
import com.katanaslendarias.registry.KLEntities;
import com.katanaslendarias.registry.KLItems;
import com.katanaslendarias.registry.KLParticles;
import com.katanaslendarias.net.KLNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import yesman.epicfight.api.animation.AnimationManager;

@Mod(KatanasLendarias.MODID)
public class KatanasLendarias {
    public static final String MODID = "katanaslendarias";
    public static final Logger LOGGER = LogUtils.getLogger();

    public KatanasLendarias(IEventBus modBus) {
        KLItems.ITEMS.register(modBus);
        KLItems.TABS.register(modBus);
        KLEntities.ENTITIES.register(modBus);
        KLParticles.PARTICLES.register(modBus);
        modBus.addListener(KLNetwork::register);
        KLSkills.SKILLS.register(modBus);
        KLMovesets.MOVESETS.register(modBus);
        KLWeapons.PRESETS.register(modBus);
        modBus.addListener(AnimationManager.AnimationRegistryEvent.class, KLAnimations::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
