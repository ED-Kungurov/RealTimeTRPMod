package com.dndmod.dndmod.client.fp.math;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 6-DOF + Scale аддитивная поза (локальные координаты вида для правой руки;
 * для левой оси X, RY, RZ зеркалятся через sideSign).
 * Поддерживает кратчайшую дугу SLERP через Quaternionf (Punchy! Standard v2).
 */
public final class FpPose {
    private static final float DEG2RAD = (float) (Math.PI / 180.0);
    private static final float RAD2DEG = (float) (180.0 / Math.PI);

    // Повторно используемые буферы без аллокаций в рендер-цикле
    private static final Quaternionf Q_A = new Quaternionf();
    private static final Quaternionf Q_B = new Quaternionf();
    private static final Vector3f EULER_OUT = new Vector3f();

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

    public FpPose copyFrom(FpPose o) {
        this.tx = o.tx;
        this.ty = o.ty;
        this.tz = o.tz;
        this.rx = o.rx;
        this.ry = o.ry;
        this.rz = o.rz;
        this.sx = o.sx;
        this.sy = o.sy;
        this.sz = o.sz;
        return this;
    }

    public FpPose copy() {
        return new FpPose().copyFrom(this);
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

    /**
     * Позиция и масштаб — lerp, вращение — кратчайшая дуга SLERP через Quaternionf
     * с double-cover защитой (dot < 0) для предотвращения gimbal lock.
     */
    public static void slerpInto(FpPose a, FpPose b, float t, FpPose out) {
        out.tx = a.tx + (b.tx - a.tx) * t;
        out.ty = a.ty + (b.ty - a.ty) * t;
        out.tz = a.tz + (b.tz - a.tz) * t;
        out.sx = a.sx + (b.sx - a.sx) * t;
        out.sy = a.sy + (b.sy - a.sy) * t;
        out.sz = a.sz + (b.sz - a.sz) * t;

        Q_A.identity().rotationYXZ(a.ry * DEG2RAD, a.rx * DEG2RAD, a.rz * DEG2RAD);
        Q_B.identity().rotationYXZ(b.ry * DEG2RAD, b.rx * DEG2RAD, b.rz * DEG2RAD);
        if (Q_A.dot(Q_B) < 0.0F) {
            Q_B.set(-Q_B.x, -Q_B.y, -Q_B.z, -Q_B.w);
        }
        Q_A.slerp(Q_B, t).getEulerAnglesYXZ(EULER_OUT);
        out.rx = EULER_OUT.x * RAD2DEG;
        out.ry = EULER_OUT.y * RAD2DEG;
        out.rz = EULER_OUT.z * RAD2DEG;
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
