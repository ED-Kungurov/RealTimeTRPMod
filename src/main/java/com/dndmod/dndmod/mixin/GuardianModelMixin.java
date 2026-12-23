package com.dndmod.dndmod.mixin;

import net.minecraft.client.model.GuardianModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.monster.Guardian;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Исправление для поворота глаза (зрачка) Стража при Wild Shape.
 * Вместо поворота всего тела поворачивается и смещается только глаз,
 * а само тело (head в модели) остается ровным.
 * Также скрывает тело при первом лице, оставляя видимым только луч лазера.
 */
@Mixin(GuardianModel.class)
public class GuardianModelMixin {
    @Shadow @Final private ModelPart root;
    @Shadow @Final private ModelPart head;
    @Shadow @Final private ModelPart eye;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/monster/Guardian;FFFFF)V", at = @At("TAIL"))
    private void onSetupAnim(Guardian guardian, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null) {
            String activeShape = mc.player.getPersistentData().getString("ActiveWildShape");
            // Проверяем, что это фиктивная сущность (dummy) нашего персонажа в Wild Shape
            if ("guardian".equals(activeShape) && guardian == com.dndmod.dndmod.client.ClientModEvents.getGuardianDummy()) {
                boolean firstPerson = mc.options.getCameraType().isFirstPerson();
                
                // Скрываем все тело при первом лице, чтобы оно не мешало обзору, но луч рендерился
                this.root.visible = !firstPerson;

                if (!firstPerson) {
                    float yawRad = netHeadYaw * 0.017453292F;
                    float pitchRad = headPitch * 0.017453292F;

                    // Сбрасываем 3D вращение глаза, так как он должен двигаться только в плоскости 2D
                    this.eye.yRot = 0.0F;
                    this.eye.xRot = 0.0F;
                    this.eye.zRot = 0.0F;

                    // Смещаем зрачок на поверхности (ванильный эффект слежения)
                    this.eye.x = -yawRad * 1.5F;
                    this.eye.y = pitchRad * 1.5F;

                    // Ограничиваем смещение зрачка, чтобы он не вылезал из глазницы
                    if (this.eye.x < -1.5F) this.eye.x = -1.5F;
                    if (this.eye.x > 1.5F) this.eye.x = 1.5F;
                    if (this.eye.y < -1.0F) this.eye.y = -1.0F;
                    if (this.eye.y > 1.0F) this.eye.y = 1.0F;

                    // Оставляем тело ровным по направлению движения/тела
                    this.head.yRot = 0.0F;
                    this.head.xRot = 0.0F;
                }
            } else {
                // Для обычных Стражей в мире тело должно быть видимым всегда
                this.root.visible = true;
            }
        }
    }
}
