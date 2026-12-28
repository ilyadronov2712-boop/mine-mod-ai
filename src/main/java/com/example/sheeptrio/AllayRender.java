package com.example.sheeptrio;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AllayRender extends MobRenderer<AllayHelper, AllayRender.Model> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(SheepTrioMod.ID, "allay_helper"), "main");

    public AllayRender(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.3F);
    }

    @Override
    public ResourceLocation getTextureLocation(AllayHelper entity) {
        return new ResourceLocation(SheepTrioMod.ID, "textures/entity/allay_helper.png");
    }

    public static class Model extends HierarchicalModel<AllayHelper> {
        private final ModelPart root;

        Model(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition r = mesh.getRoot();
            r.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -6, -3, 6, 6, 6), PartPose.offset(0, 16, 0));
            r.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 12).addBox(-2, 0, -1, 4, 6, 2), PartPose.offset(0, 16, 0));
            r.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(12, 12).addBox(0, 0, 0, 6, 5, 0), PartPose.offset(1, 16, 1));
            r.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(12, 17).addBox(-6, 0, 0, 6, 5, 0), PartPose.offset(-1, 16, 1));
            return LayerDefinition.create(mesh, 32, 32);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(AllayHelper e, float swing, float amount, float age, float yaw, float pitch) {
            float flap = 0.6F + Mth.sin(age * 0.8F) * 0.4F;
            root.getChild("left_wing").yRot = -flap;
            root.getChild("right_wing").yRot = flap;
        }
    }
}
