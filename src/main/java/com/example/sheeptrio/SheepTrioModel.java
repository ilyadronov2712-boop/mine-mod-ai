package com.example.sheeptrio;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Двухголовая овца с разметкой обычной овцы Minecraft. */
public class SheepTrioModel extends HierarchicalModel<SheepTrio> {
    private final ModelPart root;

    public SheepTrioModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createSkin() {
        return create(false);
    }

    public static LayerDefinition createWool() {
        return create(true);
    }

    private static LayerDefinition create(boolean wool) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        CubeListBuilder head = wool
                ? CubeListBuilder.create().texOffs(0, 0).addBox(-3, -4, -4, 6, 6, 6, new CubeDeformation(0.6F))
                : CubeListBuilder.create().texOffs(0, 0).addBox(-3, -4, -6, 6, 6, 8);
        r.addOrReplaceChild("talker", head, PartPose.offset(-4.5F, 6, -8));
        r.addOrReplaceChild("scientist", head, PartPose.offset(4.5F, 6, -8));
        r.addOrReplaceChild("body", CubeListBuilder.create().texOffs(28, 8)
                        .addBox(-4, -10, -7, 8, 16, 6, new CubeDeformation(wool ? 1.75F : 0)),
                PartPose.offsetAndRotation(0, 5, 2, Mth.HALF_PI, 0, 0));
        CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 16)
                .addBox(-2, 0, -2, 4, wool ? 6 : 12, 4, new CubeDeformation(wool ? 0.5F : 0));
        float[][] legs = {{-3, -5}, {3, -5}, {-3, 7}, {3, 7}};
        for (int i = 0; i < 4; i++) r.addOrReplaceChild("leg" + i, leg, PartPose.offset(legs[i][0], 12, legs[i][1]));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SheepTrio e, float swing, float amount, float age, float yaw, float pitch) {
        ModelPart talker = root.getChild("talker");
        talker.yRot = yaw * Mth.DEG_TO_RAD;
        talker.xRot = pitch * Mth.DEG_TO_RAD;
        ModelPart scientist = root.getChild("scientist");
        scientist.zRot = Mth.sin(age * 0.05F) * 0.2F;
        scientist.xRot = Mth.sin(age * 0.03F) * 0.15F;
        for (int i = 0; i < 4; i++) {
            float phase = (i == 0 || i == 3) ? 0 : Mth.PI;
            root.getChild("leg" + i).xRot = Mth.cos(swing * 0.66F + phase) * 1.4F * amount;
        }
    }
}
