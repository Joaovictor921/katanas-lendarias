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
        com.katanaslendarias.registry.KLArmor.init();
        com.katanaslendarias.registry.KLArmor.MATERIALS.register(modBus);
        com.katanaslendarias.registry.KLSounds.SOUNDS.register(modBus);
        KLItems.ITEMS.register(modBus);
        KLItems.TABS.register(modBus);
        KLEntities.ENTITIES.register(modBus);
        KLParticles.PARTICLES.register(modBus);
        modBus.addListener(KLNetwork::register);
        KLSkills.SKILLS.register(modBus);
        KLWeapons.CONDITIONALS.register(modBus);
        KLMovesets.MOVESETS.register(modBus);
        KLWeapons.PRESETS.register(modBus);
        modBus.addListener(AnimationManager.AnimationRegistryEvent.class, KLAnimations::register);
        com.katanaslendarias.combat.Samurai.init();
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            com.katanaslendarias.client.SamuraiClient.init();
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
