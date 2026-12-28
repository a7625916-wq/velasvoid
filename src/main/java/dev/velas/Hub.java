package dev.velas;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

final class Hub extends Screen {
    private static final Block[] CANDLES = {
        Blocks.BLACK_CANDLE, Blocks.GRAY_CANDLE, Blocks.LIGHT_GRAY_CANDLE, Blocks.WHITE_CANDLE,
        Blocks.CANDLE, Blocks.BROWN_CANDLE, Blocks.RED_CANDLE, Blocks.ORANGE_CANDLE, Blocks.YELLOW_CANDLE,
        Blocks.LIME_CANDLE, Blocks.GREEN_CANDLE, Blocks.CYAN_CANDLE, Blocks.LIGHT_BLUE_CANDLE,
        Blocks.BLUE_CANDLE, Blocks.PURPLE_CANDLE, Blocks.MAGENTA_CANDLE, Blocks.PINK_CANDLE};

    Hub() { super(Text.literal("Velas del piso void")); }

    @Override
    protected void init() {
        int left = width / 2 - 100;
        for (int i = 0; i < 8; i++) {
            int n = i + 1;
            add(left + i % 4 * 50, 40 + i / 4 * 22, 48, (VelasMod.floor == n ? "> " : "") + "Piso " + n, () -> {
                Builder.stop(client, "Detenido");
                VelasMod.floor = n;
                clearAndInit();
            });
        }
        add(left, 134, 98, "Altura -1", () -> { Builder.stop(client, "Detenido"); VelasMod.heightAdjust--; });
        add(left + 100, 134, 98, "Altura +1", () -> { Builder.stop(client, "Detenido"); VelasMod.heightAdjust++; });
        var speeds = VelasMod.Speed.values();
        for (int i = 0; i < speeds.length; i++) {
            var mode = speeds[i];
            add(left + i * 67, 170, 65, (VelasMod.speed == mode ? "> " : "") + mode.label, () -> {
                Builder.stop(client, "Detenido");
                VelasMod.speed = mode;
                clearAndInit();
            });
        }
        add(left, 192, 198, "CONSTRUIR", () -> { close(); Builder.start(client); });
        add(left, 214, 98, "Detener", () -> Builder.stop(client, "Detenido"));
        add(left + 100, 214, 98, "Borrar zona", () -> {
            Builder.stop(client, "Detenido");
            VelasMod.first = null;
            VelasMod.second = null;
        });
    }

    private void add(int x, int y, int w, String label, Runnable run) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> run.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = (int) Math.floor((mouseX - (width / 2 - 162)) / 19);
        if (mouseY >= 90 && mouseY < 108 && i >= 0 && i < CANDLES.length) {
            Builder.stop(client, "Detenido");
            VelasMod.candle = CANDLES[i];
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFD060);
        context.drawCenteredTextWithShadow(textRenderer, VelasMod.size(), width / 2, 25, 0xFFFFFF);
        for (int i = 0; i < CANDLES.length; i++) {
            int x = width / 2 - 162 + i * 19;
            if (CANDLES[i] == VelasMod.candle) context.fill(x, 90, x + 18, 108, 0xFFFFD060);
            context.drawItem(new ItemStack(CANDLES[i]), x + 1, 91);
        }
        context.drawCenteredTextWithShadow(textRenderer, VelasMod.candle.getName(), width / 2, 114, 0xFFFFFF);
        var targets = VelasMod.targets();
        String info = "Velas en este piso: " + targets.size()
            + (targets.isEmpty() ? "" : "  |  Altura Y: " + targets.get(0).getY());
        context.drawCenteredTextWithShadow(textRenderer, info, width / 2, 158, 0x80FF80);
    }

    @Override
    public boolean shouldPause() { return false; }
}
