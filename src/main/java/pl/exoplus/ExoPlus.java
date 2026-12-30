package pl.exoplus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.*;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import java.util.*;

public class ExoPlus implements ClientModInitializer {
    record Spot(String name, Vec3d pos, long time) { }
    static boolean logoutSpots = true, arrayList = true, hover = true;
    static int hitType = 0;
    static final String[] HITS = {"Brak", "Serca", "Ogień", "Kryt", "Totem", "Dusze", "Nutki", "Iskry", "Wiśnia"};
    private static final ParticleEffect[] FX = {null, ParticleTypes.HEART, ParticleTypes.FLAME, ParticleTypes.CRIT,
            ParticleTypes.TOTEM_OF_UNDYING, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.NOTE,
            ParticleTypes.ELECTRIC_SPARK, ParticleTypes.CHERRY_LEAVES};

    private final Map<UUID, Spot> seen = new HashMap<>(), spots = new HashMap<>();
    private final Map<UUID, Integer> gone = new HashMap<>();
    private Object world;
    private Vec3d anchor;

    @Override
    public void onInitializeClient() {
        loadSettings();
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("Exo Plus - menu", 345, "Exo Plus"));

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (mc.player == null) { anchor = null; return; }
            if (hover && Exo.airStuck()) {
                if (anchor == null) anchor = mc.player.getPos();
                mc.player.setVelocity(Vec3d.ZERO);
            } else anchor = null;
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new ClickGui());
            if (mc.world == null || mc.player == null || mc.getNetworkHandler() == null) return;
            if (anchor != null) {
                mc.player.setPosition(anchor);
                mc.player.setVelocity(Vec3d.ZERO);
            }
            if (world != mc.world) { world = mc.world; seen.clear(); spots.clear(); gone.clear(); }

            Set<UUID> visible = new HashSet<>();
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player) continue;
                visible.add(p.getUuid());
                seen.put(p.getUuid(), new Spot(p.getGameProfile().getName(), p.getPos(), 0));
            }
            // spot tylko, gdy gracz był widoczny i wyszedł z serwera (zniknął z TAB)
            seen.entrySet().removeIf(e -> {
                UUID id = e.getKey();
                if (visible.contains(id)) { gone.remove(id); return false; }
                if (mc.getNetworkHandler().getPlayerListEntry(id) == null) {
                    Spot s = e.getValue();
                    if (logoutSpots) spots.put(id, new Spot(s.name(), s.pos(), System.currentTimeMillis()));
                    gone.remove(id);
                    return true;
                }
                // nadal na serwerze po 2 s = tylko odszedł dalej, zapominamy go
                if (gone.merge(id, 1, Integer::sum) > 40) { gone.remove(id); return true; }
                return false;
            });
            spots.keySet().removeIf(id -> mc.getNetworkHandler().getPlayerListEntry(id) != null);
        });

        AttackEntityCallback.EVENT.register((player, w, hand, entity, hit) -> {
            if (w.isClient && hitType > 0) {
                for (int i = 0; i < 20; i++)
                    w.addParticle(FX[hitType], entity.getParticleX(0.8), entity.getRandomBodyY(), entity.getParticleZ(0.8),
                            (Math.random() - .5) * .4, Math.random() * .3, (Math.random() - .5) * .4);
            }
            return ActionResult.PASS;
        });

        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (!logoutSpots || ctx.consumers() == null) return;
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            Vec3d cam = ctx.camera().getPos();
            for (Spot s : spots.values()) {
                Vec3d d = s.pos().add(0, 2.3, 0).subtract(cam);
                float scale = 0.025f * (float) Math.max(1, d.length() / 10);
                var m = ctx.matrixStack();
                m.push();
                m.translate(d.x, d.y, d.z);
                m.multiply(ctx.camera().getRotation());
                m.scale(scale, -scale, scale);
                String t = "⚠ " + s.name() + " " + ago(s.time());
                tr.draw(t, -tr.getWidth(t) / 2f, 0, 0xFFFF5555, false, m.peek().getPositionMatrix(),
                        ctx.consumers(), TextRenderer.TextLayerType.SEE_THROUGH, 0x90000000, 0xF000F0);
                m.pop();
            }
        });

        HudRenderCallback.EVENT.register((g, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.options.hudHidden) return;
            if (arrayList) {
                List<String> on = new ArrayList<>();
                for (ClickGui.Module mod : ClickGui.MODULES)
                    if (mod.field() != null && Exo.on(mod.field())) on.add(mod.name());
                if (Exo.airStuck()) on.add("Air Stuck");
                on.sort(Comparator.comparingInt((String s) -> mc.textRenderer.getWidth(s)).reversed());
                int y = 2, w = g.getScaledWindowWidth();
                for (String s : on) {
                    int tw = mc.textRenderer.getWidth(s);
                    g.fill(w - tw - 8, y, w, y + 11, 0x90101018);
                    g.fill(w - 2, y, w, y + 11, ClickGui.ACCENT);
                    g.drawTextWithShadow(mc.textRenderer, s, w - tw - 5, y + 2, ClickGui.ACCENT);
                    y += 11;
                }
            }
            if (logoutSpots) {
                int y = 40;
                for (Spot s : spots.values()) {
                    g.drawTextWithShadow(mc.textRenderer, Text.literal(String.format("%s  %s  [%.0f %.0f %.0f]",
                            s.name(), ago(s.time()), s.pos().x, s.pos().y, s.pos().z)), 4, y, 0xFFFF7777);
                    y += 10;
                }
            }
        });
    }

    private static java.nio.file.Path file() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("exoplus.txt");
    }

    static void saveSettings() {
        try {
            java.nio.file.Files.writeString(file(), logoutSpots + " " + arrayList + " " + hover + " " + hitType + " " + ClickGui.theme);
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void loadSettings() {
        try {
            String[] v = java.nio.file.Files.readString(file()).trim().split(" ");
            logoutSpots = Boolean.parseBoolean(v[0]);
            arrayList = Boolean.parseBoolean(v[1]);
            hover = Boolean.parseBoolean(v[2]);
            hitType = Math.floorMod(Integer.parseInt(v[3]), HITS.length);
            ClickGui.setTheme(Integer.parseInt(v[4]));
        } catch (Exception ignored) { }
    }

    static String ago(long time) {
        long s = (System.currentTimeMillis() - time) / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }
}
