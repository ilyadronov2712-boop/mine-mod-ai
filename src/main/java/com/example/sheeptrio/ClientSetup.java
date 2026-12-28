package com.example.sheeptrio;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SheepTrioMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    static final ModelLayerLocation SKIN = new ModelLayerLocation(new ResourceLocation(SheepTrioMod.ID, "sheep_trio"), "main");
    static final ModelLayerLocation WOOL = new ModelLayerLocation(new ResourceLocation(SheepTrioMod.ID, "sheep_trio"), "wool");
    // стандартные текстуры овцы из самой игры
    private static final ResourceLocation SKIN_TEXTURE = new ResourceLocation("textures/entity/sheep/sheep.png");
    private static final ResourceLocation WOOL_TEXTURE = new ResourceLocation("textures/entity/sheep/sheep_fur.png");

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(SKIN, SheepTrioModel::createSkin);
        e.registerLayerDefinition(WOOL, SheepTrioModel::createWool);
        e.registerLayerDefinition(AllayRender.LAYER, AllayRender.Model::create);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SheepTrioMod.SHEEP.get(), Renderer::new);
        e.registerEntityRenderer(SheepTrioMod.ALLAY.get(), AllayRender::new);
    }

    static class Renderer extends MobRenderer<SheepTrio, SheepTrioModel> {
        Renderer(EntityRendererProvider.Context context) {
            super(context, new SheepTrioModel(context.bakeLayer(SKIN)), 0.7F);
            SheepTrioModel wool = new SheepTrioModel(context.bakeLayer(WOOL));
            addLayer(new RenderLayer<SheepTrio, SheepTrioModel>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, SheepTrio sheep, float swing,
                                   float amount, float partialTick, float age, float yaw, float pitch) {
                    if (sheep.isInvisible()) return;
                    wool.setupAnim(sheep, swing, amount, age, yaw, pitch);
                    wool.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WOOL_TEXTURE)), light,
                            LivingEntityRenderer.getOverlayCoords(sheep, 0), 1, 1, 1, 1);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(SheepTrio entity) {
            return SKIN_TEXTURE;
        }
    }
}
