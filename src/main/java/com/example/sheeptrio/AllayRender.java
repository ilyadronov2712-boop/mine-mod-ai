package com.example.sheeptrio;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public class AllayRender extends MobRenderer<AllayHelper, AllayRender.Model> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(SheepTrioMod.ID, "allay_helper"), "main");
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/allay/allay.png");

    public AllayRender(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.4F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(AllayHelper entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(AllayHelper entity, PoseStack pose, float partialTick) {
        pose.scale(1.4F, 1.4F, 1.4F);
    }

    @Override
    protected int getBlockLightLevel(AllayHelper entity, BlockPos pos) {
        return 15;
    }

    public static class Model extends HierarchicalModel<AllayHelper> implements ArmedModel {
        private final ModelPart root;

        Model(ModelPart root) {
            super(RenderType::entityTranslucent);
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition all = mesh.getRoot().addOrReplaceChild("all", CubeListBuilder.create(), PartPose.offset(0, 23.5F, 0));
            all.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -5, -2.5F, 5, 5, 5),
                    PartPose.offset(0, -3.99F, 0));
            PartDefinition body = all.addOrReplaceChild("body", CubeListBuilder.create()
                            .texOffs(0, 10).addBox(-1.5F, 0, -1, 3, 4, 2)
                            .texOffs(0, 16).addBox(-1.5F, 0, -1, 3, 5, 2, new CubeDeformation(-0.2F)),
                    PartPose.offset(0, -4, 0));
            body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(23, 0).addBox(-0.75F, -0.5F, -1, 1, 4, 2),
                    PartPose.offset(-1.75F, 0.5F, 0));
            body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(23, 6).addBox(-0.25F, -0.5F, -1, 1, 4, 2),
                    PartPose.offset(1.75F, 0.5F, 0));
            body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(16, 14).addBox(0, 1, 0, 0, 5, 8),
                    PartPose.offset(-0.5F, 0, 0.6F));
            body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(16, 14).addBox(0, 1, 0, 0, 5, 8),
                    PartPose.offset(0.5F, 0, 0.6F));
            return LayerDefinition.create(mesh, 32, 32);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        private ModelPart body() {
            return root.getChild("all").getChild("body");
        }

        @Override
        public void setupAnim(AllayHelper e, float swing, float amount, float age, float yaw, float pitch) {
            ModelPart head = root.getChild("all").getChild("head");
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            root.getChild("all").y = 23.5F + Mth.sin(age * 0.15F);
            float flap = 0.6F + Mth.sin(age * 0.9F) * 0.4F;
            body().getChild("right_wing").yRot = -flap;
            body().getChild("left_wing").yRot = flap;
            body().getChild("right_arm").xRot = e.getMainHandItem().isEmpty() ? 0 : -1.0F;
        }

        @Override
        public void translateToHand(HumanoidArm arm, PoseStack pose) {
            root.getChild("all").translateAndRotate(pose);
            body().translateAndRotate(pose);
            body().getChild(arm == HumanoidArm.RIGHT ? "right_arm" : "left_arm").translateAndRotate(pose);
            pose.scale(0.7F, 0.7F, 0.7F);
        }
    }
}
