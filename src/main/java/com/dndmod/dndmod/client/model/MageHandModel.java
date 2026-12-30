package com.dndmod.dndmod.client.model;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.entity.MageHandEntity;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * Ванильная Low-Poly модель «Волшебной руки» (4 целых куба: обрезанная рука игрока + 3 рваных осколка среза).
 */
public class MageHandModel extends HierarchicalModel<MageHandEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "mage_hand"), "main");

    private static final float BASE_PITCH_RAD = (float) Math.toRadians(14.0);

    private final ModelPart root;
    private final ModelPart handBody;

    public MageHandModel(ModelPart root) {
        this.root = root.getChild("root");
        this.handBody = this.root.getChild("hand_body");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition rootPart = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(),
                PartPose.offset(0.00F, 20.00F, 0.00F));

        PartDefinition handBodyPart = rootPart.addOrReplaceChild("hand_body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.00F, -2.00F, -4.00F, 4.00F, 4.00F, 6.00F),
                PartPose.offsetAndRotation(0.00F, 0.00F, 0.00F, BASE_PITCH_RAD, 0.00F, 0.00F));

        handBodyPart.addOrReplaceChild("cut_shard_top", CubeListBuilder.create()
                        .texOffs(21, 0).addBox(-1.00F, -1.00F, 0.00F, 3.00F, 2.00F, 2.00F),
                PartPose.offset(0.00F, -1.00F, 2.00F));

        handBodyPart.addOrReplaceChild("cut_shard_side", CubeListBuilder.create()
                        .texOffs(0, 11).addBox(-1.00F, -1.00F, 0.00F, 2.00F, 3.00F, 2.00F),
                PartPose.offset(-1.00F, 0.00F, 2.00F));

        handBodyPart.addOrReplaceChild("cut_wisp", CubeListBuilder.create()
                        .texOffs(9, 11).addBox(-1.00F, -1.00F, 0.00F, 2.00F, 2.00F, 2.00F),
                PartPose.offset(1.00F, 1.00F, 3.00F));

        return LayerDefinition.create(meshdefinition, 32, 32);
    }

    public static final AnimationDefinition IDLE_ANIMATION = AnimationDefinition.Builder.withLength(2.00F).looping()
            .addAnimation("hand_body", new AnimationChannel(AnimationChannel.Targets.POSITION,
                    new Keyframe(0.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(0.50F, KeyframeAnimations.posVec(0.00F, -0.70F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.50F, KeyframeAnimations.posVec(0.00F, 0.65F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("hand_body", new AnimationChannel(AnimationChannel.Targets.ROTATION,
                    new Keyframe(0.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(0.50F, KeyframeAnimations.degreeVec(-2.50F, 0.00F, 2.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.00F, KeyframeAnimations.degreeVec(1.50F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.50F, KeyframeAnimations.degreeVec(3.00F, 0.00F, -2.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("cut_shard_top", new AnimationChannel(AnimationChannel.Targets.POSITION,
                    new Keyframe(0.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(0.70F, KeyframeAnimations.posVec(0.00F, -0.35F, 0.60F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.40F, KeyframeAnimations.posVec(0.00F, 0.25F, 0.15F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("cut_shard_top", new AnimationChannel(AnimationChannel.Targets.ROTATION,
                    new Keyframe(0.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.00F, KeyframeAnimations.degreeVec(-8.00F, 4.00F, -4.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("cut_shard_side", new AnimationChannel(AnimationChannel.Targets.POSITION,
                    new Keyframe(0.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.20F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(0.50F, KeyframeAnimations.posVec(-0.30F, 0.20F, 0.75F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.20F, KeyframeAnimations.posVec(-0.10F, -0.20F, 0.10F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.20F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("cut_shard_side", new AnimationChannel(AnimationChannel.Targets.ROTATION,
                    new Keyframe(0.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.00F, KeyframeAnimations.degreeVec(6.00F, -7.00F, 5.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("cut_wisp", new AnimationChannel(AnimationChannel.Targets.POSITION,
                    new Keyframe(0.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.40F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(0.80F, KeyframeAnimations.posVec(0.35F, -0.45F, 1.30F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.60F, KeyframeAnimations.posVec(0.10F, 0.30F, 0.60F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.posVec(0.00F, 0.00F, 0.40F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .addAnimation("cut_wisp", new AnimationChannel(AnimationChannel.Targets.ROTATION,
                    new Keyframe(0.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(1.00F, KeyframeAnimations.degreeVec(12.00F, 10.00F, -8.00F), AnimationChannel.Interpolations.CATMULLROM),
                    new Keyframe(2.00F, KeyframeAnimations.degreeVec(0.00F, 0.00F, 0.00F), AnimationChannel.Interpolations.CATMULLROM)
            ))
            .build();

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(MageHandEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        // Лёгкий наклон к земле (в основном рука остаётся параллельна поверхности)
        this.handBody.xRot = BASE_PITCH_RAD;
        this.animate(entity.idleAnimationState, IDLE_ANIMATION, ageInTicks);
    }
}
