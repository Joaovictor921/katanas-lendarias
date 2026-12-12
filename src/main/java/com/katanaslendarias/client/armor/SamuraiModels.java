package com.katanaslendarias.client.armor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Armour models built from the box lists in assets/katanaslendarias/armor_models. */
public final class SamuraiModels {
    /** one box of a set: slot and body part it belongs to, origin, size, texture offset, mirrored, rotation and its pivot (or null) */
    public record Box(String slot, String part, float[] o, float[] s, int u, int v, boolean mirror, float[] r, float[] p) {
    }

    public record Sheet(int size, List<Box> boxes) {
    }

    private static final Map<ArmorSet, Sheet> SHEETS = new EnumMap<>(ArmorSet.class);
    private static final Map<String, HumanoidModel<?>> MODELS = new HashMap<>();
    private static final Map<String, float[]> PIVOT = Map.of("head", new float[] {0, 0, 0}, "body", new float[] {0, 0, 0}, "right_arm", new float[] {-5, 2, 0}, "left_arm", new float[] {5, 2, 0},
        "right_leg", new float[] {-1.9F, 12, 0}, "left_leg", new float[] {1.9F, 12, 0});

    private SamuraiModels() {
    }

    private static float[] floats(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) {
            f[i] = a.get(i).getAsFloat();
        }
        return f;
    }

    public static Sheet sheet(ArmorSet set) {
        return SHEETS.computeIfAbsent(set, s -> {
            List<Box> l = new ArrayList<>();
            try (Reader r = new InputStreamReader(Minecraft.getInstance().getResourceManager().open(KatanasLendarias.id("armor_models/" + s.id() + ".json")), StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (JsonElement e : o.getAsJsonArray("boxes")) {
                    JsonObject b = e.getAsJsonObject();
                    float[] uv = floats(b.get("uv"));
                    l.add(new Box(b.get("slot").getAsString(), b.get("part").getAsString(), floats(b.get("o")), floats(b.get("s")), (int) uv[0], (int) uv[1], b.has("m"),
                        b.has("r") ? floats(b.get("r")) : null, b.has("r") ? floats(b.get("p")) : null));
                }
                return new Sheet(o.get("size").getAsInt(), l);
            } catch (IOException ex) {
                KatanasLendarias.LOGGER.error("Armour model {} is missing", s.id(), ex);
                return new Sheet(64, l);
            }
        });
    }

    public static HumanoidModel<?> model(ArmorSet set, EquipmentSlot slot) {
        String key = set.id() + slot.getName();
        HumanoidModel<?> m = MODELS.get(key);
        if (m == null) {
            m = build(set, slot);
            MODELS.put(key, m);
        }
        return m;
    }

    private static HumanoidModel<?> build(ArmorSet set, EquipmentSlot slot) {
        Sheet sheet = sheet(set);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        for (String part : PIVOT.keySet()) {
            CubeListBuilder cubes = CubeListBuilder.create();
            for (Box b : sheet.boxes) {
                if (b.slot.equals(slot.getName()) && b.part.equals(part) && b.r == null) {
                    add(cubes, b);
                }
            }
            float[] at = PIVOT.get(part);
            PartDefinition def = root.addOrReplaceChild(part, cubes, PartPose.offset(at[0], at[1], at[2]));
            int i = 0;
            for (Box b : sheet.boxes) {
                if (b.slot.equals(slot.getName()) && b.part.equals(part) && b.r != null) {
                    CubeListBuilder c = CubeListBuilder.create();
                    add(c, b);
                    def.addOrReplaceChild(part + "_" + i++, c, PartPose.offsetAndRotation(b.p[0], b.p[1], b.p[2], b.r[0], b.r[1], b.r[2]));
                }
            }
        }
        return new HumanoidModel<LivingEntity>(LayerDefinition.create(mesh, sheet.size, sheet.size).bakeRoot());
    }

    private static void add(CubeListBuilder c, Box b) {
        c.texOffs(b.u, b.v).mirror(b.mirror).addBox(b.o[0], b.o[1], b.o[2], b.s[0], b.s[1], b.s[2]);
    }

    /** one textured face in the space of its body part (pixels), for effects that draw the armour themselves */
    public record Quad(String part, Vector3f[] at, float[] u, float[] v) {
    }

    /** faces of the given body parts of a set */
    public static List<Quad> quads(ArmorSet set, Set<String> parts) {
        Sheet sheet = sheet(set);
        List<Quad> out = new ArrayList<>();
        for (Box b : sheet.boxes) {
            if (!parts.contains(b.part) || b.slot.equals("feet")) {
                continue;
            }
            float x = b.o[0], y = b.o[1], z = b.o[2], w = b.s[0], h = b.s[1], d = b.s[2], x1 = x + w, y1 = y + h, z1 = z + d, u = b.u, v = b.v;
            float[][][] f = {
                {{x, y, z}, {x1, y, z}, {x1, y1, z}, {x, y1, z}, {u + d, v + d, w, h}}, {{x1, y, z1}, {x, y, z1}, {x, y1, z1}, {x1, y1, z1}, {u + 2 * d + w, v + d, w, h}},
                {{x, y, z1}, {x, y, z}, {x, y1, z}, {x, y1, z1}, {u, v + d, d, h}}, {{x1, y, z}, {x1, y, z1}, {x1, y1, z1}, {x1, y1, z}, {u + d + w, v + d, d, h}},
                {{x, y, z1}, {x1, y, z1}, {x1, y, z}, {x, y, z}, {u + d, v, w, d}}, {{x, y1, z}, {x1, y1, z}, {x1, y1, z1}, {x, y1, z1}, {u + d + w, v, w, d}}};
            Matrix3f rot = b.r == null ? null : new Matrix3f().rotationZYX(b.r[2], b.r[1], b.r[0]);
            for (float[][] q : f) {
                Vector3f[] at = new Vector3f[4];
                for (int i = 0; i < 4; i++) {
                    at[i] = new Vector3f(q[i][0], q[i][1], q[i][2]);
                    if (rot != null) {
                        rot.transform(at[i]).add(b.p[0], b.p[1], b.p[2]);
                    }
                }
                float s = sheet.size, u0 = q[4][0] / s, v0 = q[4][1] / s, u1 = (q[4][0] + q[4][2]) / s, v1 = (q[4][1] + q[4][3]) / s;
                float a = b.mirror ? u1 : u0, c = b.mirror ? u0 : u1;
                out.add(new Quad(b.part, at, new float[] {a, c, c, a}, new float[] {v0, v0, v1, v1}));
            }
        }
        return out;
    }

    public static float[] pivot(String part) {
        return PIVOT.get(part);
    }
}
