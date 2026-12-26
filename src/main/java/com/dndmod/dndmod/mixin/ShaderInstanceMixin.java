package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientDarkvisionController;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.Program;
import com.mojang.blaze3d.shaders.Uniform;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderInstance.class)
public class ShaderInstanceMixin {

    @Shadow
    @Final
    private int programId;

    @Unique
    private int dndmod$darkvisionUniformLoc = -1;

    @WrapOperation(
        method = "getOrCreate(Lnet/minecraft/server/packs/resources/ResourceProvider;Lcom/mojang/blaze3d/shaders/Program$Type;Ljava/lang/String;)Lcom/mojang/blaze3d/shaders/Program;",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/shaders/Program;compileShader(Lcom/mojang/blaze3d/shaders/Program$Type;Ljava/lang/String;Ljava/io/InputStream;Ljava/lang/String;Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;)Lcom/mojang/blaze3d/shaders/Program;"
        )
    )
    private static Program dndmod$patchDarkvisionVertexShader(
            Program.Type type,
            String name,
            InputStream shaderData,
            String sourceName,
            GlslPreprocessor preprocessor,
            Operation<Program> original) throws IOException {
        if (type != Program.Type.VERTEX) {
            return original.call(type, name, shaderData, sourceName, preprocessor);
        }
        byte[] raw = shaderData.readAllBytes();
        String src = new String(raw, StandardCharsets.UTF_8);
        boolean hasLightmapCall = src.contains("minecraft_sample_lightmap(Sampler2, UV2)")
                || src.contains("texelFetch(Sampler2, UV2 / 16, 0)");
        // БАГФИКС: Тёмное зрение через туман (RenderFog) скрывало далёкие факелы и лаву как слепота.
        // ПРИЧИНА: Туман перекрывает весь экран на дистанции независимо от освещённости блока.
        // РЕШЕНИЕ: Патчим вершинные шейдеры с lightmap (Sampler2), добавляя локальный минимум света
        // с плавным затуханием по vertexDistance — яркие блоки и далёкие факелы остаются на 100% видимы,
        // днём изменений нет, а в темноте за пределами радиуса зрения темнота сохраняется естественной.
        if (!src.contains("DndDarkvision")
                && hasLightmapCall
                && src.contains("uniform sampler2D Sampler2;")
                && src.contains("vertexDistance =")) {
            String helper = "uniform sampler2D Sampler2;\n"
                    + "uniform vec4 DndDarkvision;\n"
                    + "vec4 dndmod_apply_darkvision(vec4 lm, float dist) {\n"
                    + "    if (DndDarkvision.x <= 0.5) return lm;\n"
                    + "    float falloff = 1.0 - smoothstep(DndDarkvision.y, DndDarkvision.z, dist);\n"
                    + "    float floorVal = DndDarkvision.w * falloff;\n"
                    + "    vec3 tint = DndDarkvision.x > 1.5 ? vec3(1.0, 1.0, 1.0) : vec3(0.88, 0.93, 1.0);\n"
                    + "    return vec4(max(lm.rgb, tint * floorVal), lm.a);\n"
                    + "}";
            String patched = src.replace("uniform sampler2D Sampler2;", helper)
                    .replace("minecraft_sample_lightmap(Sampler2, UV2)",
                            "dndmod_apply_darkvision(minecraft_sample_lightmap(Sampler2, UV2), vertexDistance)")
                    .replace("texelFetch(Sampler2, UV2 / 16, 0)",
                            "dndmod_apply_darkvision(texelFetch(Sampler2, UV2 / 16, 0), vertexDistance)");
            return original.call(type, name, new ByteArrayInputStream(patched.getBytes(StandardCharsets.UTF_8)), sourceName, preprocessor);
        }
        return original.call(type, name, new ByteArrayInputStream(raw), sourceName, preprocessor);
    }

    @Inject(method = "updateLocations()V", at = @At("TAIL"))
    private void dndmod$cacheDarkvisionUniformLocation(CallbackInfo ci) {
        this.dndmod$darkvisionUniformLoc = Uniform.glGetUniformLocation(this.programId, "DndDarkvision");
    }

    @Inject(method = "apply()V", at = @At("TAIL"))
    private void dndmod$uploadDarkvisionUniform(CallbackInfo ci) {
        if (this.dndmod$darkvisionUniformLoc != -1) {
            GL20.glUniform4f(
                    this.dndmod$darkvisionUniformLoc,
                    ClientDarkvisionController.getMode(),
                    ClientDarkvisionController.getClearDistance(),
                    ClientDarkvisionController.getMaxDistance(),
                    ClientDarkvisionController.getFloorBrightness()
            );
        }
    }
}
