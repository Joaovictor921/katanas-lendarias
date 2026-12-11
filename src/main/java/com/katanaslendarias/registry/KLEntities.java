package com.katanaslendarias.registry;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.entity.FallingBladeEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KLEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, KatanasLendarias.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<FallingBladeEntity>> FALLING_BLADE = ENTITIES.register("falling_blade",
        () -> EntityType.Builder.<FallingBladeEntity>of(FallingBladeEntity::new, MobCategory.MISC)
            .sized(0.6F, 0.6F)
            .clientTrackingRange(12)
            .updateInterval(1)
            .noSave()
            .fireImmune()
            .build("falling_blade"));

    private KLEntities() {
    }
}
