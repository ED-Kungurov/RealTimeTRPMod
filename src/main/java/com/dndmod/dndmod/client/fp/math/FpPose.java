package com.dndmod.dndmod.client.fp.math;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * 6-DOF + Scale аддитивная поза (локальные координаты вида для правой руки;
 * для левой оси X, RY, RZ зеркалятся через sideSign).
 */
public final class FpPose {
    public float tx, ty, tz;
    public float rx, ry, rz;
    public float sx = 1.0F, sy = 1.0F, sz = 1.0F;

    public FpPose() {
    }

    public FpPose(float tx, float ty, float tz, float rx, float ry, float rz) {
        this.tx = tx;
        this.ty = ty;
        this.tz = tz;
        this.rx = rx;
        this.ry = ry;
        this.rz = rz;
    }

    public FpPose setZero() {
        tx = ty = tz = rx = ry = rz = 0.0F;
        sx = sy = sz = 1.0F;
        return this;
    }

    public FpPose addWeighted(FpPose other, float weight) {
        this.tx += other.tx * weight;
        this.ty += other.ty * weight;
        this.tz += other.tz * weight;
        this.rx += other.rx * weight;
        this.ry += other.ry * weight;
        this.rz += other.rz * weight;
        this.sx += (other.sx - 1.0F) * weight;
        this.sy += (other.sy - 1.0F) * weight;
        this.sz += (other.sz - 1.0F) * weight;
        return this;
    }

    public static void lerpInto(FpPose a, FpPose b, float t, FpPose out) {
        out.tx = a.tx + (b.tx - a.tx) * t;
        out.ty = a.ty + (b.ty - a.ty) * t;
        out.tz = a.tz + (b.tz - a.tz) * t;
        out.rx = a.rx + (b.rx - a.rx) * t;
        out.ry = a.ry + (b.ry - a.ry) * t;
        out.rz = a.rz + (b.rz - a.rz) * t;
        out.sx = a.sx + (b.sx - a.sx) * t;
        out.sy = a.sy + (b.sy - a.sy) * t;
        out.sz = a.sz + (b.sz - a.sz) * t;
    }

    public void applyTo(PoseStack poseStack, float sideSign, float pivotX, float pivotY, float pivotZ) {
        poseStack.translate(tx * sideSign, ty, tz);
        poseStack.translate(pivotX * sideSign, pivotY, pivotZ);
        if (ry != 0.0F) poseStack.mulPose(Axis.YP.rotationDegrees(ry * sideSign));
        if (rx != 0.0F) poseStack.mulPose(Axis.XP.rotationDegrees(rx));
        if (rz != 0.0F) poseStack.mulPose(Axis.ZP.rotationDegrees(rz * sideSign));
        if (sx != 1.0F || sy != 1.0F || sz != 1.0F) poseStack.scale(sx, sy, sz);
        poseStack.translate(-pivotX * sideSign, -pivotY, -pivotZ);
    }
}
