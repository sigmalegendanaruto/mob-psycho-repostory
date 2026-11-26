package dev.esper.client;

import dev.esper.Emotion;
import dev.esper.EsperMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.*;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.Random;

/** The Blockbench model (ESPER_Psychic_Implant.bbmodel) converted to a ModelPart tree, worn on the forehead. */
public class ImplantModel {
    public static final EntityModelLayer LAYER = new EntityModelLayer(new Identifier(EsperMod.ID, "implant"), "main");
    static final Identifier BASE = new Identifier(EsperMod.ID, "textures/entity/implant.png");
    static final Identifier GLOW = new Identifier(EsperMod.ID, "textures/entity/implant_glow.png");
    static ModelPart PART;

    static void add(ModelPartData root, String n, int u, int v, float x, float y, float z, float sx, float sy, float sz) {
        root.addChild(n, ModelPartBuilder.create().uv(u, v).cuboid(x, y, z, sx, sy, sz), ModelTransform.NONE);
    }

    public static TexturedModelData data() {
        ModelData md = new ModelData();
        ModelPartData root = md.getRoot();
        add(root,"c0",0,0,-4f,-4f,-2f,8f,8f,4f);
        add(root,"c1",24,0,-3f,-3f,-3f,6f,6f,1f);
        add(root,"c2",38,0,-2f,-2f,-4f,4f,4f,1f);
        add(root,"c3",48,0,-1.5f,-1.5f,-5f,3.0f,3.0f,1.5f);
        add(root,"c4",0,12,-6f,-2f,-1f,2f,4f,2f);
        add(root,"c5",8,12,4f,-2f,-1f,2f,4f,2f);
        add(root,"c6",16,12,-3f,-3f,2f,6f,6f,1f);
        add(root,"c7",30,12,-3.5f,2.5f,-3.3f,1.0f,1.0f,1.1999999999999997f);
        add(root,"c8",36,12,-3.5f,-3.5f,-3.3f,1.0f,1.0f,1.1999999999999997f);
        add(root,"c9",42,12,2.5f,2.5f,-3.3f,1.0f,1.0f,1.1999999999999997f);
        add(root,"c10",48,12,2.5f,-3.5f,-3.3f,1.0f,1.0f,1.1999999999999997f);
        add(root,"c11",54,12,-2.95f,-1.5f,-3.2f,0.7000000000000002f,3.0f,0.5f);
        add(root,"c12",58,12,2.25f,-1.5f,-3.2f,0.7000000000000002f,3.0f,0.5f);
        return TexturedModelData.of(md, 64, 64);
    }

    /** Called by Fabric's ArmorRenderer for the helmet slot. */
    public static void renderWorn(MatrixStack m, VertexConsumerProvider vcp, ItemStack stack, LivingEntity e, EquipmentSlot slot,
                                  int light, BipedEntityModel<LivingEntity> ctx) {
        if (slot != EquipmentSlot.HEAD) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (PART == null) PART = mc.getEntityModelLoader().getModelPart(LAYER);
        ClientState s = ClientState.MAP.get(e.getUuid());
        float pct = s == null ? 0 : s.percent;
        int st = s == null ? 0 : s.state;
        Emotion em = Emotion.byId(s == null ? 0 : s.emotion);
        long time = mc.world == null ? 0 : mc.world.getTime();
        float pulse = 0.5f + 0.5f * (float) Math.sin((time + mc.getTickDelta()) * (0.12 + pct / 100.0 * 0.4));
        boolean unstable = st == 2 || st == 3;
        float inten = pct < 1 && st == 0 ? 0.2f : 0.25f + 0.75f * Math.min(100f, pct) / 100f;
        if (st == 1 || unstable) inten = 1f;
        float r = em.r(), g = em.g(), b = em.b();
        if (unstable) {
            boolean f = (time / 3) % 2 == 0;
            r = f ? 1f : 0.17f; g = f ? 0.17f : 1f; b = f ? 0.84f : 0.94f;
        }
        m.push();
        ctx.head.rotate(m);
        m.translate(0, -6.5 / 16.0, -5.5 / 16.0);
        m.scale(0.5f, 0.5f, 0.5f);
        PART.render(m, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(BASE)), light, OverlayTexture.DEFAULT_UV, 1f, 1f, 1f, 1f);
        float k = inten * (0.6f + 0.4f * pulse);
        VertexConsumer glow = vcp.getBuffer(RenderLayer.getEyes(GLOW));
        PART.render(m, glow, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, r * k, g * k, b * k, 1f);
        if (unstable) {
            // the shell comes apart into drifting energy fragments
            for (int i = 0; i < 4; i++) {
                Random rnd = new Random(time / 2 * 31 + i + e.getId() * 131L);
                m.push();
                m.translate((rnd.nextFloat() - .5f) * 0.9f, (rnd.nextFloat() - .5f) * 0.9f, (rnd.nextFloat() - .5f) * 0.9f);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rnd.nextFloat() * 360f));
                m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rnd.nextFloat() * 360f));
                PART.render(m, vcp.getBuffer(RenderLayer.getEyes(GLOW)), LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        OverlayTexture.DEFAULT_UV, r * .5f, g * .5f, b * .5f, 1f);
                m.pop();
            }
        }
        m.pop();
    }
}
