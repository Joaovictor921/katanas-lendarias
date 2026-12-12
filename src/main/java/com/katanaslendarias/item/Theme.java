package com.katanaslendarias.item;

import com.katanaslendarias.registry.KLItems;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.item.Item;
import org.joml.Vector3f;

/** Visual identity of each legendary katana: colours used by slashes, rings and projectiles. */
public enum Theme {
    AURUM(new Vector3f(1.0F, 0.78F, 0.18F), new Vector3f(1.0F, 0.97F, 0.70F)),
    CRIMSON(new Vector3f(0.90F, 0.04F, 0.10F), new Vector3f(0.25F, 0.0F, 0.02F)),
    STORM(new Vector3f(0.30F, 0.82F, 1.0F), new Vector3f(0.92F, 0.97F, 1.0F)),
    VOID(new Vector3f(0.58F, 0.12F, 0.95F), new Vector3f(0.08F, 0.0F, 0.18F)),
    PURPLE(new Vector3f(0.82F, 0.25F, 0.95F), new Vector3f(0.35F, 0.12F, 0.95F)),
    ATOMIC(new Vector3f(0.55F, 1.0F, 0.75F), new Vector3f(0.95F, 1.0F, 0.95F)),
    FROST(new Vector3f(0.55F, 0.88F, 1.0F), new Vector3f(0.92F, 0.98F, 1.0F)),
    INFERNO(new Vector3f(1.0F, 0.42F, 0.05F), new Vector3f(1.0F, 0.85F, 0.3F)),
    SILENT(new Vector3f(0.85F, 0.88F, 0.95F), new Vector3f(0.35F, 0.4F, 0.55F)),
    GRAVITY(new Vector3f(0.35F, 0.45F, 1.0F), new Vector3f(0.02F, 0.02F, 0.1F)),
    TERRA(new Vector3f(0.75F, 0.55F, 0.3F), new Vector3f(0.35F, 0.25F, 0.15F)),
    DOMINION(new Vector3f(0.95F, 0.75F, 0.35F), new Vector3f(0.4F, 0.9F, 0.6F)),
    WIND(new Vector3f(0.7F, 1.0F, 0.85F), new Vector3f(0.95F, 1.0F, 0.98F)),
    TIDE(new Vector3f(0.15F, 0.55F, 0.95F), new Vector3f(0.6F, 0.95F, 1.0F)),
    TITAN(new Vector3f(0.6F, 0.58F, 0.55F), new Vector3f(1.0F, 0.55F, 0.2F)),
    SHADOW(new Vector3f(0.35F, 0.2F, 0.55F), new Vector3f(0.05F, 0.0F, 0.1F)),
    NATURE(new Vector3f(0.35F, 0.85F, 0.3F), new Vector3f(0.55F, 0.35F, 0.15F)),
    DRAGON(new Vector3f(1.0F, 0.4F, 0.08F), new Vector3f(1.0F, 0.85F, 0.3F)),
    CRYSTAL(new Vector3f(0.75F, 0.45F, 1.0F), new Vector3f(1.0F, 0.85F, 1.0F)),
    VENOM(new Vector3f(0.45F, 0.9F, 0.1F), new Vector3f(0.15F, 0.3F, 0.0F)),
    LUNAR(new Vector3f(0.85F, 0.88F, 1.0F), new Vector3f(0.4F, 0.45F, 0.7F));

    public final Vector3f primary;
    public final Vector3f secondary;

    Theme(Vector3f primary, Vector3f secondary) {
        this.primary = primary;
        this.secondary = secondary;
    }

    public DustParticleOptions dust(float size) {
        return new DustParticleOptions(this.primary, size);
    }

    public DustParticleOptions dust2(float size) {
        return new DustParticleOptions(this.secondary, size);
    }

    public DustColorTransitionOptions fade(float size) {
        return new DustColorTransitionOptions(this.primary, this.secondary, size);
    }

    public Item item() {
        return switch (this) {
            case AURUM -> KLItems.AURUM_KATANA.get();
            case CRIMSON -> KLItems.CRIMSON_KATANA.get();
            case STORM -> KLItems.STORM_KATANA.get();
            case VOID -> KLItems.VOID_KATANA.get();
            case PURPLE -> KLItems.PURPLE_KATANA.get();
            case ATOMIC -> KLItems.ATOMIC_KATANA.get();
            case FROST -> KLItems.FROST_KATANA.get();
            case INFERNO -> KLItems.INFERNO_KATANA.get();
            case SILENT -> KLItems.SILENT_KATANA.get();
            case GRAVITY -> KLItems.GRAVITY_KATANA.get();
            case TERRA -> KLItems.TERRA_KATANA.get();
            case DOMINION -> KLItems.DOMINION_KATANA.get();
            case WIND -> KLItems.WIND_KATANA.get();
            case TIDE -> KLItems.TIDE_KATANA.get();
            case TITAN -> KLItems.TITAN_KATANA.get();
            case SHADOW -> KLItems.SHADOW_KATANA.get();
            case NATURE -> KLItems.NATURE_KATANA.get();
            case DRAGON -> KLItems.DRAGON_KATANA.get();
            case CRYSTAL -> KLItems.CRYSTAL_KATANA.get();
            case VENOM -> KLItems.VENOM_KATANA.get();
            case LUNAR -> KLItems.LUNAR_KATANA.get();
        };
    }

    /** index into the client effect palette (0-3 first katanas, 4-7 special colours, 8+ newer katanas) */
    public int palette() {
        return this.ordinal() < 4 ? this.ordinal() : this.ordinal() + 4;
    }

    /** stars of the katana: 1, 2 or 3; decides how much an ultimate destroys */
    public int tier() {
        return switch (this) {
            case STORM, FROST, INFERNO, WIND, TIDE, NATURE, CRYSTAL -> 1;
            case AURUM, VOID, PURPLE, ATOMIC, GRAVITY, DRAGON, LUNAR -> 3;
            default -> 2;
        };
    }

    public static Theme byId(int id) {
        Theme[] v = values();
        return v[Math.floorMod(id, v.length)];
    }
}
