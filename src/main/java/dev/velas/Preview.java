package dev.velas;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Muestra las velas reales que faltan, con un marco para verlas en la oscuridad. */
final class Preview {
    static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        MatrixStack matrices = context.matrixStack();
        var targets = VelasMod.targets();
        if (targets.isEmpty() || client.world == null || matrices == null || context.consumers() == null) return;
        Vec3d cam = context.camera().getPos();
        BlockState state = VelasMod.candle.getDefaultState();

        for (BlockPos p : targets) {
            if (client.world.getBlockState(p).isOf(VelasMod.candle)) continue;
            matrices.push();
            matrices.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z);
            client.getBlockRenderManager().renderBlockAsEntity(state, matrices, context.consumers(),
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }

        Matrix4f m = matrices.peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        for (BlockPos p : targets) {
            boolean done = client.world.getBlockState(p).isOf(VelasMod.candle);
            float x = (float) (p.getX() - cam.x), y = (float) (p.getY() - cam.y), z = (float) (p.getZ() - cam.z);
            box(buffer, m, x + 0.3f, y, z + 0.3f, x + 0.7f, y + 0.6f, z + 0.7f, done ? 0xFF40FF60 : 0xFFFFFFFF);
        }
        BuiltBuffer built = buffer.endNullable();
        if (built == null) return;
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.disableDepthTest();
        BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.enableDepthTest();
    }

    private static void box(BufferBuilder b, Matrix4f m, float x0, float y0, float z0,
                            float x1, float y1, float z1, int argb) {
        float[] x = {x0, x1}, y = {y0, y1}, z = {z0, z1};
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                b.vertex(m, x0, y[i], z[j]).color(argb);
                b.vertex(m, x1, y[i], z[j]).color(argb);
                b.vertex(m, x[i], y0, z[j]).color(argb);
                b.vertex(m, x[i], y1, z[j]).color(argb);
                b.vertex(m, x[i], y[j], z0).color(argb);
                b.vertex(m, x[i], y[j], z1).color(argb);
            }
        }
    }
}
