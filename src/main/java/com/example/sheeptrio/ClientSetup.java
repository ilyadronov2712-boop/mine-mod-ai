package com.example.sheeptrio;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SheepTrioMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(SheepTrioMod.ID, "sheep_trio"), "main");

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(LAYER, SheepTrioModel::create);
        e.registerLayerDefinition(AllayRender.LAYER, AllayRender.Model::create);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(SheepTrioMod.SHEEP.get(), Renderer::new);
        e.registerEntityRenderer(SheepTrioMod.ALLAY.get(), AllayRender::new);
    }

    static class Renderer extends MobRenderer<SheepTrio, SheepTrioModel> {
        Renderer(EntityRendererProvider.Context context) {
            super(context, new SheepTrioModel(context.bakeLayer(LAYER)), 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(SheepTrio entity) {
            return new ResourceLocation(SheepTrioMod.ID, "textures/entity/sheep_trio.png");
        }
    }
}
