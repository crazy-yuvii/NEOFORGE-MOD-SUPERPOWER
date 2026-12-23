package com.draco.superpowers.client;

import com.draco.superpowers.data.PlayerPowerData;
import com.draco.superpowers.network.MindReadPayload;
import com.draco.superpowers.power.PowerType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

public final class PowerHudOverlay {
    private static final int BG_DARK = 0xB80E121B;
    private static final int KEY_BG = 0xE01E293B;
    private static final int TEXT_MAIN = 0xFFF1F5F9;
    private static final int TEXT_MUTED = 0xFF94A3B8;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientPowerState.isHudVisible() || mc.player == null || mc.options.hideGui) return;

        PlayerPowerData data = ClientPowerState.getData(mc.player.getUUID());
        PowerType active = data.activePower();
        if (active == null) return;

        List<PowerType> unlocked = data.unlockedOrdered();
        Font font = mc.font;
        int sw = g.guiWidth();
        int sh = g.guiHeight();

        int accent = data.isSuppressed() ? 0xFFEF4444 : active.argbColor();
        int cardW = 142;
        int rowH = 16;
        int gap = 3;

        boolean showSwap = unlocked.size() > 1;
        boolean showEnergy = data.energy() < 99.5f;
        boolean showSpin = data.isSpinCharging();

        int bottomY = sh - 10;
        int rightX = sw - 10;
        int x = rightX - cardW;

        // 1. Optional ultra-thin energy strip (ONLY appears while regenerating!)
        if (showEnergy) {
            int barH = 3;
            int barY = bottomY - barH;
            g.fill(x, barY, rightX, bottomY, 0xCC1E293B);
            int fillW = Math.round((data.energy() / PlayerPowerData.MAX_ENERGY) * cardW);
            g.fill(x, barY, x + fillW, bottomY, accent);
            bottomY = barY - gap;
        }

        // 2. Swap button strip (only when 2+ powers unlocked)
        if (showSwap) {
            int y = bottomY - rowH;
            drawKeyRow(g, font, x, y, cardW, rowH,
                keyName(ModKeybinds.SWAP), "Swap (" + unlocked.size() + ")",
                0xFF64748B, 0, 0, false);
            bottomY = y - gap;
        }

        // 3. Secondary (Heavy / Cooldown) button strip
        {
            int y = bottomY - rowH;
            int cd = ClientPowerState.getLocalSecondaryCd();
            int cdMax = ClientPowerState.getLocalSecondaryCdMax();
            drawKeyRow(g, font, x, y, cardW, rowH,
                keyName(ModKeybinds.SECONDARY), active.secondaryLabel(),
                accent, cd, cdMax, false);
            bottomY = y - gap;
        }

        // 4. Primary button strip (with live 3-second spin momentum bar when charging Flight!)
        {
            int y = bottomY - rowH;
            int cd = ClientPowerState.getLocalPrimaryCd();
            int cdMax = ClientPowerState.getLocalPrimaryCdMax();
            boolean activeToggle = isPrimaryToggleOn(data, active);
            drawKeyRow(g, font, x, y, cardW, rowH,
                keyName(ModKeybinds.PRIMARY),
                showSpin ? "Spin Momentum " + Math.round(data.spinProgress() * 100) + "%" : active.primaryLabel(),
                accent, cd, cdMax, activeToggle);

            if (showSpin) {
                int fillW = Math.round(data.spinProgress() * cardW);
                int barColor = data.spinProgress() >= 0.96f ? 0xFFFACC15 : accent;
                g.fill(x, y + rowH - 2, x + fillW, y + rowH, barColor);
            }
            bottomY = y - gap;
        }

        // 5. Minimal Header Strip: 12x12 Icon + Active Power Name + Tier Stars
        {
            int headH = 17;
            int y = bottomY - headH;
            g.fill(x, y, rightX, y + headH, BG_DARK);
            g.fill(rightX - 2, y, rightX, y + headH, accent);
            g.blit(active.hudIcon(), x + 4, y + 2, 0, 0, 12, 12, 12, 12);

            String title = data.isSuppressed() ? "SUPPRESSED" : active.displayName();
            g.drawString(font, title, x + 20, y + 5, accent, true);

            int tier = data.getTier(active);
            String stars = "★".repeat(Math.max(1, Math.min(3, tier)));
            g.drawString(font, stars, rightX - font.width(stars) - 6, y + 5, 0xFFFACC15, false);
            bottomY = y - gap - 2;
        }

        // 6. Jean Grey Mind Reading Target Strip (ONLY appears when Mind Reading is ON & looking at a target!)
        if (data.mindReadActive() && !data.isSuppressed()) {
            MindReadPayload mr = ClientPowerState.getMindRead();
            if (mr.hasTarget()) {
                int mrH = mr.targetPower().isEmpty() ? 27 : 37;
                int y = bottomY - mrH;
                g.fill(x, y, rightX, y + mrH, 0xCC1A0F1F);
                g.fill(rightX - 2, y, rightX, y + mrH, PowerType.JEAN_GREY.argbColor());

                g.drawString(font, mr.targetName(), x + 5, y + 4, 0xFFF9A8D4, true);
                String stats = String.format("HP %.0f/%.0f  ARM %d", mr.health(), mr.maxHealth(), mr.armor());
                g.drawString(font, stats, x + 5, y + 15, TEXT_MAIN, false);
                if (!mr.targetPower().isEmpty()) {
                    g.drawString(font, "Power: " + mr.targetPower(), x + 5, y + 25, 0xFF38BDF8, false);
                }
            }
        }
    }

    private static void drawKeyRow(
        GuiGraphics g, Font font, int x, int y, int w, int h,
        String keyLabel, String actionLabel, int accent,
        int cdTicks, int cdMax, boolean toggleOn
    ) {
        g.fill(x, y, x + w, y + h, BG_DARK);
        g.fill(x + w - 2, y, x + w, y + h, toggleOn ? 0xFF22C55E : accent);

        // Cooldown fill overlay
        if (cdTicks > 0 && cdMax > 0) {
            float frac = Math.min(1.0f, cdTicks / (float) cdMax);
            int cdW = Math.round(frac * (w - 2));
            g.fill(x, y, x + cdW, y + h, 0x55EF4444);
        }

        // Clean key badge pill
        int badgeW = Math.max(14, font.width(keyLabel) + 6);
        g.fill(x + 3, y + 2, x + 3 + badgeW, y + h - 2, KEY_BG);
        g.drawString(font, keyLabel, x + 3 + (badgeW - font.width(keyLabel)) / 2, y + 4, 0xFFFFFFFF, false);

        // Action label
        int textX = x + badgeW + 7;
        g.drawString(font, actionLabel, textX, y + 4, cdTicks > 0 ? TEXT_MUTED : TEXT_MAIN, false);

        // Right-aligned status (cooldown seconds or ON dot)
        if (cdTicks > 0) {
            String sec = String.format("%.1fs", cdTicks / 20.0f);
            g.drawString(font, sec, x + w - font.width(sec) - 5, y + 4, 0xFFFCA5A5, false);
        } else if (toggleOn) {
            g.drawString(font, "ON", x + w - font.width("ON") - 5, y + 4, 0xFF4ADE80, false);
        }
    }

    private static boolean isPrimaryToggleOn(PlayerPowerData data, PowerType p) {
        return switch (p) {
            case FLIGHT -> data.flightActive();
            case SPEED -> data.speedAuraActive();
            case STRENGTH -> data.strengthAuraActive();
            case PHASING -> data.invisibilityActive();
            case JEAN_GREY -> data.mindReadActive();
            case ELEMENTAL -> data.flameAuraActive();
        };
    }

    private static String keyName(net.minecraft.client.KeyMapping km) {
        String raw = km.getTranslatedKeyMessage().getString();
        return raw.length() > 4 ? raw.substring(0, 4).toUpperCase() : raw.toUpperCase();
    }
}
