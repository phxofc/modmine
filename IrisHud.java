package br.com.aurora;

import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.LightLayer;

/** Visor da ÍRIS: só aparece com o capacete e em primeira pessoa. */
public class IrisHud implements HudElement {
    private static final int CYAN = 0xFF5CF2E0, WHITE = 0xFFE8FFFF, RED = 0xFFFF5C7A, PANEL = 0x66081820;

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        var level = mc.level;
        if (p == null || level == null || !mc.options.getCameraType().isFirstPerson()
                || !Suit.wearingHelmet(p)) return;

        int w = g.guiWidth(), h = g.guiHeight();
        BlockPos pos = p.blockPosition();

        // moldura do visor
        for (int[] c : new int[][]{{4, 4, 1, 1}, {w - 4, 4, -1, 1}, {4, h - 4, 1, -1}, {w - 4, h - 4, -1, -1}}) {
            rect(g, c[0], c[1], c[0] + 40 * c[2], c[1] + 2 * c[3]);
            rect(g, c[0], c[1], c[0] + 2 * c[2], c[1] + 30 * c[3]);
        }
        g.fill(0, 0, w, h, 0x0A20E0D0);

        int ground = 0;
        BlockPos.MutableBlockPos m = pos.mutable().move(0, -1, 0);
        while (ground < 384 && level.getBlockState(m).isAir()) { m.move(0, -1, 0); ground++; }

        var biome = level.getBiome(pos);
        String biomeName = biome.unwrapKey().map(k -> k.identifier().getPath().replace('_', ' ')).orElse("?");
        String weather = level.isThundering() ? "tempestade" : level.isRaining() ? "chuva" : "limpo";
        var v = p.position().subtract(p.xOld, p.yOld, p.zOld);
        double speed = v.length() * 20 * 3.6;

        panel(g, mc, 10, 12, "ÍRIS // AMBIENTE",
                "Altitude: Y " + pos.getY(),
                "Acima do solo: " + ground + " m",
                "Coord: " + pos.getX() + " / " + pos.getZ(),
                "Direção: " + direction(p.getYRot()),
                "Bioma: " + biomeName,
                String.format(Locale.ROOT, "Temp. do bioma: %.2f", biome.value().getBaseTemperature()),
                "Clima: " + weather,
                "Luz: " + level.getBrightness(LightLayer.BLOCK, pos) + " / céu "
                        + level.getBrightness(LightLayer.SKY, pos),
                "Dimensão: " + level.dimension().identifier().getPath());

        int threats = 0;
        double nearest = Double.MAX_VALUE;
        String name = "nenhuma";
        for (var e : level.entitiesForRendering()) {
            if (e instanceof Enemy && e instanceof LivingEntity && e.isAlive()) {
                double d = e.distanceTo(p);
                if (d > 48) continue;
                threats++;
                if (d < nearest) { nearest = d; name = e.getName().getString(); }
            }
        }
        panel(g, mc, w - 160, 12, "TRAJE",
                String.format(Locale.ROOT, "Integridade: %.0f%%", 100 * p.getHealth() / p.getMaxHealth()),
                String.format(Locale.ROOT, "Velocidade: %.0f km/h", speed),
                "Voo: " + (p.getAbilities().flying ? "ATIVO" : "espera"),
                "Ameaças (48 m): " + threats,
                "Próxima: " + name,
                threats == 0 ? "Distância: --" : String.format(Locale.ROOT, "Distância: %.0f m", nearest));

        // retícula e alvo
        int cx = w / 2, cy = h / 2;
        int color = mc.crosshairPickEntity instanceof Enemy ? RED : CYAN;
        g.fill(cx - 14, cy - 14, cx - 8, cy - 13, color);
        g.fill(cx + 8, cy - 14, cx + 14, cy - 13, color);
        g.fill(cx - 14, cy + 13, cx - 8, cy + 14, color);
        g.fill(cx + 8, cy + 13, cx + 14, cy + 14, color);
        if (mc.crosshairPickEntity instanceof LivingEntity t) {
            g.text(mc.font, String.format(Locale.ROOT, "%s  %.0f HP", t.getName().getString(), t.getHealth()),
                    cx + 18, cy - 4, color, true);
        }
        if (p.getHealth() <= 6) g.text(mc.font, "ALERTA: DANO CRÍTICO", cx - 55, cy - 40, RED, true);
    }

    private static void rect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
        g.fill(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2), CYAN);
    }

    private static void panel(GuiGraphicsExtractor g, Minecraft mc, int x, int y, String title, String... lines) {
        g.fill(x - 4, y - 4, x + 150, y + 12 + lines.length * 10, PANEL);
        g.text(mc.font, title, x, y, CYAN, true);
        for (int i = 0; i < lines.length; i++) g.text(mc.font, lines[i], x, y + 12 + i * 10, WHITE, true);
    }

    private static String direction(float yaw) {
        String[] d = {"Sul", "Sudoeste", "Oeste", "Noroeste", "Norte", "Nordeste", "Leste", "Sudeste"};
        return d[Math.floorMod(Math.round(yaw / 45f), 8)];
    }
}
