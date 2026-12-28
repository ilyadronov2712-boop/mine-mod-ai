package com.example.sheeptrio;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

public class SheepTrioModel extends HierarchicalModel<SheepTrio> {
    private final ModelPart root;

    public SheepTrioModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        r.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -7, 8, 8, 14), PartPose.offset(0, 12, 0));
        head(r, "talker", 0, 24, 0, 5);
        head(r, "scientist", 24, 24, -6, 9);
        head(r, "allay", 0, 36, 6, 9);
        float[][] legs = {{-3, -5}, {3, -5}, {-3, 5}, {3, 5}};
        for (int i = 0; i < 4; i++) {
            r.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(24, 36).addBox(-2, 0, -2, 4, 8, 4),
                    PartPose.offset(legs[i][0], 16, legs[i][1]));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void head(PartDefinition r, String name, int u, int v, float x, float y) {
        r.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(-3, -3, -5, 6, 6, 6), PartPose.offset(x, y, -8));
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
        root.getChild("scientist").zRot = Mth.sin(age * 0.05F) * 0.2F;
        root.getChild("allay").y = 9 + Mth.sin(age * 0.2F);
        for (int i = 0; i < 4; i++) {
            float phase = (i == 0 || i == 3) ? 0 : Mth.PI;
            root.getChild("leg" + i).xRot = Mth.cos(swing * 0.66F + phase) * 1.4F * amount;
        }
    }
}
