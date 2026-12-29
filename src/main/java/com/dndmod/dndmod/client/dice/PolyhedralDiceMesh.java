package com.dndmod.dndmod.client.dice;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Точные выпуклые 3D-многогранники единичного радиуса для всех видов кубов (d4..d20).
 * Геометрия и UV-развёртка 1:1 совпадают с генератором default_blue.png и dice_3d_preview.png.
 */
public final class PolyhedralDiceMesh {

    public static final int ATLAS_COLS = 8;
    public static final int ATLAS_ROWS = 4;

    public static final class Face {
        public final Vector3f[] vertices;
        public final float[] u;
        public final float[] v;
        public final Vector3f normal;
        public final float planeDist;
        public final int value;
        public final Quaternionf targetRotation;

        Face(Vector3f[] vertices, float[] u, float[] v, Vector3f normal, float planeDist, int value, Quaternionf targetRotation) {
            this.vertices = vertices;
            this.u = u;
            this.v = v;
            this.normal = normal;
            this.planeDist = planeDist;
            this.value = value;
            this.targetRotation = targetRotation;
        }
    }

    private static final Map<DieType, PolyhedralDiceMesh> CACHE = new EnumMap<>(DieType.class);

    private final Face[] faces;
    private final Map<Integer, Face> byValue = new HashMap<>();

    private PolyhedralDiceMesh(Face[] faces) {
        this.faces = faces;
        for (Face f : faces) {
            byValue.put(f.value, f);
        }
    }

    public Face[] getFaces() {
        return faces;
    }

    public Quaternionf getTargetRotationForFace(int faceValue) {
        Face f = byValue.get(faceValue);
        if (f == null) {
            f = faces[0];
        }
        return new Quaternionf(f.targetRotation);
    }

    public static PolyhedralDiceMesh get(DieType type) {
        return CACHE.computeIfAbsent(type, PolyhedralDiceMesh::build);
    }

    private static PolyhedralDiceMesh build(DieType type) {
        List<Face> list = new ArrayList<>();
        switch (type) {
            case D4 -> buildD4(list);
            case D6 -> buildD6(list);
            case D8 -> buildD8(list);
            case D10 -> buildD10(list);
            case D12 -> buildD12(list);
            case D20 -> buildD20(list);
        }
        return new PolyhedralDiceMesh(list.toArray(new Face[0]));
    }

    private static void buildD4(List<Face> out) {
        Vector3f[] v = {
                norm(1, 1, 1),
                norm(1, -1, -1),
                norm(-1, 1, -1),
                norm(-1, -1, 1)
        };
        int[][] idx = {{0, 2, 1}, {0, 1, 3}, {0, 3, 2}, {1, 2, 3}};
        for (int i = 0; i < idx.length; i++) {
            Vector3f a = v[idx[i][0]];
            Vector3f b = v[idx[i][1]];
            Vector3f c = v[idx[i][2]];
            Vector3f centroid = new Vector3f(a).add(b).add(c).mul(1.0f / 3.0f);
            Vector3f upDir = new Vector3f(a).sub(centroid);
            out.add(makeFace(new Vector3f[]{a, b, c}, i + 1, centroid, upDir, 0.25f));
        }
    }

    private static void buildD6(List<Face> out) {
        float s = (float) (1.0 / Math.sqrt(3.0));
        // Противоположные грани дают в сумме 7
        addQuad(out, 1, new Vector3f(s, s, s), new Vector3f(s, -s, s), new Vector3f(s, -s, -s), new Vector3f(s, s, -s), new Vector3f(0, 1, 0));
        addQuad(out, 6, new Vector3f(-s, s, -s), new Vector3f(-s, -s, -s), new Vector3f(-s, -s, s), new Vector3f(-s, s, s), new Vector3f(0, 1, 0));
        addQuad(out, 2, new Vector3f(-s, s, -s), new Vector3f(-s, s, s), new Vector3f(s, s, s), new Vector3f(s, s, -s), new Vector3f(0, 0, -1));
        addQuad(out, 5, new Vector3f(-s, -s, s), new Vector3f(-s, -s, -s), new Vector3f(s, -s, -s), new Vector3f(s, -s, s), new Vector3f(0, 0, 1));
        addQuad(out, 3, new Vector3f(-s, s, s), new Vector3f(-s, -s, s), new Vector3f(s, -s, s), new Vector3f(s, s, s), new Vector3f(0, 1, 0));
        addQuad(out, 4, new Vector3f(s, s, -s), new Vector3f(s, -s, -s), new Vector3f(-s, -s, -s), new Vector3f(-s, s, -s), new Vector3f(0, 1, 0));
    }

    private static void addQuad(List<Face> out, int val, Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f up) {
        out.add(makeFace(new Vector3f[]{a, b, c, d}, val, null, up, 0.38f));
    }

    private static void buildD8(List<Face> out) {
        Vector3f px = new Vector3f(1, 0, 0), nx = new Vector3f(-1, 0, 0);
        Vector3f py = new Vector3f(0, 1, 0), ny = new Vector3f(0, -1, 0);
        Vector3f pz = new Vector3f(0, 0, 1), nz = new Vector3f(0, 0, -1);
        Vector3f[][] defs = {
                {py, pz, px}, {py, px, nz}, {py, nz, nx}, {py, nx, pz},
                {ny, nx, nz}, {ny, nz, px}, {ny, px, pz}, {ny, pz, nx}
        };
        int[] vals = {1, 2, 3, 4, 8, 7, 6, 5};
        for (int i = 0; i < defs.length; i++) {
            Vector3f[] vs = defs[i];
            Vector3f c = new Vector3f(vs[0]).add(vs[1]).add(vs[2]).mul(1.0f / 3.0f);
            out.add(makeFace(vs, vals[i], c, new Vector3f(vs[0]).sub(c), 0.25f));
        }
    }

    private static void buildD10(List<Face> out) {
        double a = Math.cos(Math.PI / 5.0);
        float r = 0.96f;
        float h = 0.96f;
        float yU = (float) (h * (1.0 - a) / (1.0 + a));
        Vector3f top = new Vector3f(0, h, 0);
        Vector3f bot = new Vector3f(0, -h, 0);
        Vector3f[] upper = new Vector3f[5];
        Vector3f[] lower = new Vector3f[5];
        for (int i = 0; i < 5; i++) {
            double ang = 2.0 * Math.PI * i / 5.0;
            upper[i] = new Vector3f((float) (r * Math.cos(ang)), yU, (float) (r * Math.sin(ang)));
            double angL = ang + Math.PI / 5.0;
            lower[i] = new Vector3f((float) (r * Math.cos(angL)), -yU, (float) (r * Math.sin(angL)));
        }
        int[] topVals = {1, 3, 5, 7, 9};
        int[] botVals = {2, 4, 6, 8, 10};
        for (int i = 0; i < 5; i++) {
            int ni = (i + 1) % 5;
            Vector3f ct = kiteCenter(top, upper[i], lower[i], upper[ni]);
            out.add(makeFace(new Vector3f[]{top, upper[i], lower[i], upper[ni]}, topVals[i], ct, new Vector3f(top).sub(ct), 0.27f));

            Vector3f cb = kiteCenter(bot, lower[ni], upper[ni], lower[i]);
            out.add(makeFace(new Vector3f[]{bot, lower[ni], upper[ni], lower[i]}, botVals[i], cb, new Vector3f(bot).sub(cb), 0.27f));
        }
    }

    private static Vector3f kiteCenter(Vector3f apex, Vector3f leftV, Vector3f opp, Vector3f rightV) {
        Vector3f midSide = new Vector3f(leftV).add(rightV).mul(0.5f);
        return new Vector3f(midSide).mul(0.55f)
                .add(new Vector3f(apex).mul(0.22f))
                .add(new Vector3f(opp).mul(0.23f));
    }

    private static void buildD12(List<Face> out) {
        Vector3f[] icoV = icosahedronVerts();
        int[][] icoF = icosahedronFaces();
        Vector3f[] dualVerts = new Vector3f[20];
        for (int i = 0; i < 20; i++) {
            dualVerts[i] = new Vector3f(icoV[icoF[i][0]])
                    .add(icoV[icoF[i][1]])
                    .add(icoV[icoF[i][2]])
                    .normalize();
        }
        int[] vals = {1, 12, 2, 11, 3, 10, 4, 9, 5, 8, 6, 7};
        boolean[] used = new boolean[12];
        List<Integer> paired = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            if (used[i]) continue;
            int opp = -1;
            float best = -2.0f;
            for (int j = 0; j < 12; j++) {
                if (j == i || used[j]) continue;
                float score = -icoV[i].dot(icoV[j]);
                if (score > best) {
                    best = score;
                    opp = j;
                }
            }
            paired.add(i);
            paired.add(opp);
            used[i] = true;
            used[opp] = true;
        }
        for (int pi = 0; pi < 12; pi++) {
            int vi = paired.get(pi);
            Vector3f n = new Vector3f(icoV[vi]);
            List<Integer> adj = new ArrayList<>(5);
            for (int fi = 0; fi < 20; fi++) {
                int[] f = icoF[fi];
                if (f[0] == vi || f[1] == vi || f[2] == vi) {
                    adj.add(fi);
                }
            }
            Vector3f refUp = Math.abs(n.y) < 0.92f ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, -1);
            Vector3f up = new Vector3f(refUp).sub(new Vector3f(n).mul(refUp.dot(n))).normalize();
            Vector3f right = new Vector3f(up).cross(n).normalize();
            adj.sort(Comparator.comparingDouble(fi -> Math.atan2(dualVerts[fi].dot(up), dualVerts[fi].dot(right))));
            Vector3f[] poly = new Vector3f[adj.size()];
            for (int k = 0; k < adj.size(); k++) {
                poly[k] = dualVerts[adj.get(k)];
            }
            out.add(makeFace(poly, vals[pi], null, up, 0.32f));
        }
    }

    private static void buildD20(List<Face> out) {
        Vector3f[] icoV = icosahedronVerts();
        int[][] icoF = icosahedronFaces();
        Vector3f[] normals = new Vector3f[20];
        for (int i = 0; i < 20; i++) {
            normals[i] = new Vector3f(icoV[icoF[i][0]])
                    .add(icoV[icoF[i][1]])
                    .add(icoV[icoF[i][2]])
                    .normalize();
        }
        boolean[] used = new boolean[20];
        int[] valMap = new int[20];
        int nextLow = 1;
        for (int i = 0; i < 20; i++) {
            if (used[i]) continue;
            int opp = -1;
            float best = -2.0f;
            for (int j = 0; j < 20; j++) {
                if (j == i || used[j]) continue;
                float score = -normals[i].dot(normals[j]);
                if (score > best) {
                    best = score;
                    opp = j;
                }
            }
            valMap[i] = nextLow;
            valMap[opp] = 21 - nextLow;
            nextLow++;
            used[i] = true;
            used[opp] = true;
        }
        for (int fi = 0; fi < 20; fi++) {
            int[] f = icoF[fi];
            Vector3f a = icoV[f[0]], b = icoV[f[1]], c = icoV[f[2]];
            Vector3f centroid = new Vector3f(a).add(b).add(c).mul(1.0f / 3.0f);
            Vector3f upDir = new Vector3f(a).sub(centroid);
            out.add(makeFace(new Vector3f[]{a, b, c}, valMap[fi], centroid, upDir, 0.25f));
        }
    }

    private static Vector3f[] icosahedronVerts() {
        float phi = (float) ((1.0 + Math.sqrt(5.0)) * 0.5);
        return new Vector3f[]{
                norm(-1, phi, 0), norm(1, phi, 0), norm(-1, -phi, 0), norm(1, -phi, 0),
                norm(0, -1, phi), norm(0, 1, phi), norm(0, -1, -phi), norm(0, 1, -phi),
                norm(phi, 0, -1), norm(phi, 0, 1), norm(-phi, 0, -1), norm(-phi, 0, 1)
        };
    }

    private static int[][] icosahedronFaces() {
        return new int[][]{
                {0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11},
                {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
                {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9},
                {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}
        };
    }

    private static Face makeFace(Vector3f[] rawVerts, int value, Vector3f customCenter, Vector3f customUp, float inradiusUv) {
        Vector3f[] verts = Arrays.copyOf(rawVerts, rawVerts.length);
        Vector3f c = new Vector3f();
        for (Vector3f v : verts) c.add(v);
        c.mul(1.0f / verts.length);

        Vector3f e1 = new Vector3f(verts[1]).sub(verts[0]);
        Vector3f e2 = new Vector3f(verts[2]).sub(verts[0]);
        Vector3f n = e1.cross(e2, new Vector3f()).normalize();
        if (n.dot(c) < 0.0f) {
            for (int i = 0, j = verts.length - 1; i < j; i++, j--) {
                Vector3f tmp = verts[i];
                verts[i] = verts[j];
                verts[j] = tmp;
            }
            n.negate();
        }

        Vector3f fc = customCenter != null ? new Vector3f(customCenter) : c;
        Vector3f up;
        if (customUp != null) {
            up = new Vector3f(customUp).sub(new Vector3f(n).mul(customUp.dot(n))).normalize();
        } else {
            Vector3f refUp = Math.abs(n.y) < 0.92f ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, -1);
            up = new Vector3f(refUp).sub(new Vector3f(n).mul(refUp.dot(n))).normalize();
        }
        Vector3f right = new Vector3f(up).cross(n).normalize();

        float[] px = new float[verts.length];
        float[] py = new float[verts.length];
        for (int i = 0; i < verts.length; i++) {
            Vector3f d = new Vector3f(verts[i]).sub(fc);
            px[i] = d.dot(right);
            py[i] = d.dot(up);
        }

        float inradius = Float.MAX_VALUE;
        float circumradius = 0.0f;
        for (int i = 0; i < verts.length; i++) {
            int j = (i + 1) % verts.length;
            float r = (float) Math.hypot(px[i], py[i]);
            if (r > circumradius) circumradius = r;
            float ex = px[j] - px[i];
            float ey = py[j] - py[i];
            float elen = (float) Math.hypot(ex, ey);
            if (elen > 1e-6f) {
                float dist = Math.abs(ex * (-py[i]) - ey * (-px[i])) / elen;
                if (dist < inradius) inradius = dist;
            }
        }

        float scale = inradiusUv / Math.max(inradius, 1e-5f);
        if (circumradius * scale > 0.475f) {
            scale = 0.475f / circumradius;
        }

        int idx = value - 1;
        int col = idx % ATLAS_COLS;
        int row = idx / ATLAS_COLS;
        float uMin = col / (float) ATLAS_COLS;
        float vMin = row / (float) ATLAS_ROWS;
        float du = 1.0f / ATLAS_COLS;
        float dv = 1.0f / ATLAS_ROWS;

        float[] uArr = new float[verts.length];
        float[] vArr = new float[verts.length];
        for (int i = 0; i < verts.length; i++) {
            float tu = 0.5f + px[i] * scale;
            float tv = 0.5f - py[i] * scale;
            uArr[i] = uMin + tu * du;
            vArr[i] = vMin + tv * dv;
        }

        Quaternionf targetQ = quatFromBasisRows(right, up, n);
        float planeDist = n.dot(verts[0]);
        return new Face(verts, uArr, vArr, n, planeDist, value, targetQ);
    }

    private static Quaternionf quatFromBasisRows(Vector3f right, Vector3f up, Vector3f normal) {
        float m00 = right.x, m01 = right.y, m02 = right.z;
        float m10 = up.x, m11 = up.y, m12 = up.z;
        float m20 = normal.x, m21 = normal.y, m22 = normal.z;
        float tr = m00 + m11 + m22;
        float x, y, z, w;
        if (tr > 0.0f) {
            float s = (float) Math.sqrt(tr + 1.0f) * 2.0f;
            w = 0.25f * s;
            x = (m21 - m12) / s;
            y = (m02 - m20) / s;
            z = (m10 - m01) / s;
        } else if (m00 > m11 && m00 > m22) {
            float s = (float) Math.sqrt(1.0f + m00 - m11 - m22) * 2.0f;
            w = (m21 - m12) / s;
            x = 0.25f * s;
            y = (m01 + m10) / s;
            z = (m02 + m20) / s;
        } else if (m11 > m22) {
            float s = (float) Math.sqrt(1.0f + m11 - m00 - m22) * 2.0f;
            w = (m02 - m20) / s;
            x = (m01 + m10) / s;
            y = 0.25f * s;
            z = (m12 + m21) / s;
        } else {
            float s = (float) Math.sqrt(1.0f + m22 - m00 - m11) * 2.0f;
            w = (m10 - m01) / s;
            x = (m02 + m20) / s;
            y = (m12 + m21) / s;
            z = 0.25f * s;
        }
        return new Quaternionf(x, y, z, w).normalize();
    }

    private static Vector3f norm(float x, float y, float z) {
        return new Vector3f(x, y, z).normalize();
    }
}
