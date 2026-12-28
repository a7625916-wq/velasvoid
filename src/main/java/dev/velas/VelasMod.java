package dev.velas;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class VelasMod implements ClientModInitializer {
    static BlockPos first, second;
    static int floor = 1;
    static Speed speed = Speed.NORMAL;
    static int heightAdjust = 0;
    static Block candle = Blocks.BLACK_CANDLE;

    enum Speed {
        NORMAL("Normal", 4, 20, false), FAST("Fast", 3, 10, true), SUPER("Super fast", 2, 0, true);

        final String label;
        final int aim, wait;
        final boolean sprint;

        Speed(String label, int aim, int wait, boolean sprint) {
            this.label = label;
            this.aim = aim;
            this.wait = wait;
            this.sprint = sprint;
        }
    }

    @Override
    public void onInitializeClient() {
        KeyBinding hub = key("hub", GLFW.GLFW_KEY_H);
        KeyBinding stop = key("stop", GLFW.GLFW_KEY_G);

        AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> {
            if (!world.isClient || !player.getStackInHand(hand).isOf(Items.GOLDEN_PICKAXE)) return ActionResult.PASS;
            if (!Builder.running && !pos.equals(first)) {
                first = pos.toImmutable();
                say("Esquina 1 lista. " + size());
            }
            return ActionResult.FAIL;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient || !player.getStackInHand(hand).isOf(Items.GOLDEN_PICKAXE)) return ActionResult.PASS;
            if (!Builder.running && !hit.getBlockPos().equals(second)) {
                second = hit.getBlockPos().toImmutable();
                say("Esquina 2 lista. " + size());
            }
            return ActionResult.FAIL;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (hub.wasPressed()) client.setScreen(new Hub());
            while (stop.wasPressed()) Builder.stop(client, "Detenido");
            Builder.tick(client);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            Builder.stop(client, null);
            first = null;
            second = null;
        }));
        WorldRenderEvents.AFTER_ENTITIES.register(Preview::render);
    }

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.velas." + name, InputUtil.Type.KEYSYM, code, "category.velas"));
    }

    static boolean longIsX() {
        return Math.abs(second.getX() - first.getX()) >= Math.abs(second.getZ() - first.getZ());
    }

    static String size() {
        if (first == null || second == null) return "Falta la otra esquina";
        int x = Math.abs(second.getX() - first.getX()) + 1, z = Math.abs(second.getZ() - first.getZ()) + 1;
        return "Largo " + Math.max(x, z) + " x corto " + Math.min(x, z);
    }

    /** Lugares del piso elegido. La esquina 1 es el bloque de suelo (1, 1). */
    static List<BlockPos> targets() {
        List<BlockPos> out = new ArrayList<>();
        if (first == null || second == null) return out;
        int dx = second.getX() - first.getX(), dz = second.getZ() - first.getZ();
        boolean x = longIsX();
        int longSize = Math.abs(x ? dx : dz) + 1, shortSize = Math.abs(x ? dz : dx) + 1;
        if (longSize > 200 || shortSize > 200) return out;
        int sx = dx < 0 ? -1 : 1, sz = dz < 0 ? -1 : 1;
        int y = first.getY() + 1 + 2 * (floor - 1) + heightAdjust;
        for (int[] p : Pattern.positions(floor, longSize, shortSize)) {
            out.add(new BlockPos(first.getX() + sx * (x ? p[0] : p[1]), y, first.getZ() + sz * (x ? p[1] : p[0])));
        }
        return out;
    }

    static void say(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) client.player.sendMessage(Text.literal("[Velas] " + message), false);
    }
}
