package dev.velas;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Vuela encima de cada lugar, se detiene, mira el suelo, hace clic y comprueba. */
final class Builder {
    static boolean running;
    private static List<BlockPos> targets;
    private static ClientWorld world;
    private static int index, aimTicks, waitTicks, tries, skipped, skippedInRow, stalled, pass, clock;
    private static double best;

    static void start(MinecraftClient client) {
        stop(client, null);
        if (client.player == null) return;
        targets = VelasMod.targets();
        if (targets.isEmpty()) { VelasMod.say("Marca las dos esquinas con el pico de oro"); return; }
        if (!client.player.getAbilities().allowFlying) { VelasMod.say("Activa el vuelo primero"); return; }
        world = client.world;
        index = skipped = skippedInRow = pass = 0;
        running = true;
        resetTarget();
        VelasMod.say("Construyendo piso " + VelasMod.floor + ": " + targets.size() + " velas. G para detener");
    }

    static void stop(MinecraftClient client, String reason) {
        if (!running) return;
        running = false;
        release(client);
        if (reason != null) VelasMod.say(reason);
    }

    private static void resetTarget() {
        aimTicks = waitTicks = tries = stalled = 0;
        best = Double.MAX_VALUE;
    }

    private static void next() {
        index++;
        resetTarget();
    }

    private static void skip(MinecraftClient client, String why) {
        skipped++;
        VelasMod.say("Omitida " + targets.get(index).toShortString() + ": " + why);
        next();
        if (++skippedInRow >= 4) stop(client, "4 fallos seguidos, me detengo. Revisa la zona y la altura en el HUB");
    }

    static void tick(MinecraftClient client) {
        if (!running) return;
        ClientPlayerEntity player = client.player;
        if (player == null || client.world != world || player.isDead()) { stop(client, null); return; }
        if (client.currentScreen != null) { release(client); return; }
        clock++;
        if (index >= targets.size()) {
            if (VelasMod.speed.wait == 0 && pass < 3) {
                release(client);
                if (++waitTicks < 30) return; // margen para que responda el servidor
                List<BlockPos> missing = targets.stream()
                    .filter(p -> !client.world.getBlockState(p).isOf(VelasMod.candle)).toList();
                waitTicks = 0;
                if (!missing.isEmpty()) {
                    pass++;
                    targets = missing;
                    index = skipped = skippedInRow = 0;
                    resetTarget();
                    VelasMod.say("Repaso: faltan " + missing.size());
                    return;
                }
            }
            stop(client, "Piso " + VelasMod.floor + " terminado. Omitidas: " + skipped);
            return;
        }
        if (!player.getAbilities().allowFlying) { stop(client, "Ya no tienes permiso de vuelo"); return; }
        if (!player.getAbilities().flying) {
            player.getAbilities().flying = true;
            player.sendAbilitiesUpdate();
        }

        BlockPos pos = targets.get(index);
        // En el repaso se confirma cada vela, también en Super fast.
        int confirm = pass > 0 ? 20 : VelasMod.speed.wait;
        if (waitTicks > 0) { // espera la respuesta del servidor
            release(client);
            if (--waitTicks == 0) {
                if (client.world.getBlockState(pos).isOf(VelasMod.candle)) {
                    skippedInRow = 0;
                    next();
                } else if (tries >= 3) {
                    skip(client, "el servidor no la deja");
                }
            }
            return;
        }

        Vec3d goal = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        Vec3d here = player.getPos();
        double distance = here.distanceTo(goal);
        boolean close = Math.hypot(goal.x - here.x, goal.z - here.z) < 0.7 && Math.abs(goal.y - here.y) < 0.6;
        if (!close) {
            aimTicks = 0;
            if (distance < best - 0.2) { best = distance; stalled = 0; }
            else if (++stalled > 100) { stop(client, "No puedo avanzar: hay algo en el camino"); return; }
            fly(client, goal);
            return;
        }
        release(client);
        if (player.getVelocity().lengthSquared() > 0.01) return;

        if (client.world.getBlockState(pos).isOf(VelasMod.candle)) { next(); return; }
        if (!client.world.getBlockState(pos).isReplaceable()) { skip(client, "ya hay otro bloque"); return; }
        if (!VelasMod.candle.getDefaultState().canPlaceAt(client.world, pos)) { skip(client, "no hay suelo debajo"); return; }
        if (!selectCandle(client)) return;

        Vec3d point = new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        lookAt(player, point);
        if (++aimTicks < VelasMod.speed.aim) return; // el servidor recibe el giro antes del clic
        aimTicks = 0;
        tries++;
        BlockHitResult hit = new BlockHitResult(point, Direction.UP, pos.down(), false);
        ActionResult result = client.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) player.swingHand(Hand.MAIN_HAND);
        if (confirm == 0) next();
        else waitTicks = confirm;
    }

    private static void lookAt(ClientPlayerEntity player, Vec3d point) {
        Vec3d d = point.subtract(player.getEyePos());
        // Casi en vertical se conserva el giro horizontal para no dar saltos.
        if (Math.hypot(d.x, d.z) > 0.05) {
            player.setYaw((float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(d.z, d.x)) - 90));
        }
        player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private static boolean selectCandle(MinecraftClient client) {
        var inventory = client.player.getInventory();
        var item = VelasMod.candle.asItem();
        for (int i = 0; i < 9; i++) {
            if (inventory.getStack(i).isOf(item)) { inventory.selectedSlot = i; return true; }
        }
        for (int source = 9; source < 36; source++) {
            if (!inventory.getStack(source).isOf(item)) continue;
            for (int slot = 0; slot < 9; slot++) {
                ItemStack stack = inventory.getStack(slot);
                if (stack.isEmpty()) {
                    client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId,
                        source, slot, SlotActionType.SWAP, client.player);
                    return false;
                }
            }
            stop(client, "Deja una casilla libre en la barra");
            return false;
        }
        stop(client, "No te quedan velas de ese color");
        return false;
    }

    private static void fly(MinecraftClient client, Vec3d goal) {
        ClientPlayerEntity player = client.player;
        Vec3d here = player.getPos(), v = player.getVelocity();
        double dy = goal.y - here.y - v.y * 2;
        // Primero la altura y luego en horizontal.
        boolean level = Math.abs(goal.y - here.y) < 1.5;
        double dx = level ? goal.x - here.x - v.x * 4 : 0;
        double dz = level ? goal.z - here.z - v.z * 4 : 0;
        double flat = Math.hypot(goal.x - here.x, goal.z - here.z);
        // Lejos: mira hacia el destino para poder usar sprint.
        boolean sprint = VelasMod.speed.sprint && level && flat > 4;
        if (sprint) player.setYaw((float) (Math.toDegrees(Math.atan2(goal.z - here.z, goal.x - here.x)) - 90));
        double yaw = Math.toRadians(player.getYaw());
        double forward = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
        double left = dx * Math.cos(yaw) + dz * Math.sin(yaw);
        GameOptions o = client.options;
        // Si el servidor da más velocidad de vuelo, cerca del destino avanza a toques.
        int boost = Math.max(1, Math.round(player.getAbilities().getFlySpeed() / 0.05f));
        boolean push = flat > 2 * boost || clock % boost == 0;
        o.forwardKey.setPressed(push && forward > 0.25);
        o.backKey.setPressed(push && forward < -0.25);
        o.leftKey.setPressed(push && left > 0.25);
        o.rightKey.setPressed(push && left < -0.25);
        player.setSprinting(sprint);
        o.jumpKey.setPressed(dy > 0.25);
        o.sneakKey.setPressed(dy < -0.25);
    }

    private static void release(MinecraftClient client) {
        GameOptions o = client.options;
        if (client.player != null) client.player.setSprinting(false);
        for (var key : new net.minecraft.client.option.KeyBinding[]{
                o.forwardKey, o.backKey, o.leftKey, o.rightKey, o.jumpKey, o.sneakKey}) {
            key.setPressed(false);
        }
    }
}
