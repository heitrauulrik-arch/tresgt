package de.obsidian.autortp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.toast.Toast;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Locale;

/**
 * Erkennt "Activity Inspector: base detected", stoppt Auto RTP und spielt einen Alarm,
 * bis er mit der An/Aus-Taste (J) oder im Menü quittiert wird.
 */
public final class BaseAlarm {
    private static boolean active = false;
    private static int ticks = 0;
    private static String lastInfo = "";
    /** Bis zu diesem Zeitpunkt (ms) wird kein neuer Alarm gestartet. */
    private static long muteUntil = 0;
    /** Schon gemeldete Texte – dieselbe Meldung startet den Alarm nicht ein zweites Mal. */
    private static final java.util.Set<String> seen = new java.util.HashSet<>();

    private BaseAlarm() {}

    public static boolean isActive() {
        return active;
    }

    // ---------- Erkennung ----------

    public static void checkToast(Toast toast) {
        if (toast == null) return;
        StringBuilder sb = new StringBuilder();
        Class<?> c = toast.getClass();
        // alle Text-/String-Felder der Toast-Klasse (und Oberklassen) einsammeln
        while (c != null && c != Object.class) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    appendValue(sb, f.get(toast));
                } catch (Throwable ignored) {
                }
            }
            c = c.getSuperclass();
        }
        checkText(sb.toString());
    }

    private static void appendValue(StringBuilder sb, Object v) {
        if (v instanceof Text t) {
            sb.append(t.getString()).append(' ');
        } else if (v instanceof String s) {
            sb.append(s).append(' ');
        } else if (v instanceof OrderedText o) {
            o.accept((index, style, codePoint) -> {
                sb.appendCodePoint(codePoint);
                return true;
            });
            sb.append(' ');
        } else if (v instanceof Collection<?> col) {
            for (Object e : col) {
                if (e instanceof Text || e instanceof String || e instanceof OrderedText) appendValue(sb, e);
            }
        }
    }

    public static void checkText(String raw) {
        if (raw == null || raw.isEmpty()) return;
        AutoRtpConfig cfg = AutoRtpClient.CONFIG;
        if (cfg == null || !cfg.alarmOnBase) return;
        if (posting) return; // eigene Chatmeldungen nicht erneut auswerten
        String text = raw.toLowerCase(Locale.ROOT);
        if (text.contains("[auto rtp]")) return;
        for (String keyword : cfg.alarmRequired) {
            if (!text.contains(keyword.toLowerCase(Locale.ROOT))) return;
        }
        boolean any = false;
        for (String keyword : cfg.alarmTriggers) {
            if (text.contains(keyword.toLowerCase(Locale.ROOT))) { any = true; break; }
        }
        if (!any) return;
        // "(Activity Inspector) Spieler erkannt" -> Spieler-Alarm, sonst Base-Alarm
        boolean player = text.contains("spieler") || text.contains("player");
        String clean = raw.trim();
        trigger(player ? "SPIELER ERKANNT" : "BASE ERKANNT", clean, clean, true);
    }

    /** true, während die Mod selbst etwas in den Chat schreibt. */
    private static boolean posting = false;

    private static void say(MinecraftClient mc, Text msg) {
        if (mc.player == null) return;
        posting = true;
        try {
            mc.player.sendMessage(msg, false);
        } finally {
            posting = false;
        }
    }

    // ---------- Auslösen / Stoppen ----------

    public static void trigger(String info) {
        trigger("BASE ERKANNT", info, info, true);
    }

    /** Spieler in Reichweite (wie bei Tracers): Makro stoppen, optional Alarm. */
    public static void triggerPlayer(String info) {
        trigger("SPIELER ERKANNT", info, null, AutoRtpClient.CONFIG.alarmOnPlayer);
    }

    private static String lastTitle = "BASE ERKANNT";

    private static void trigger(String title, String info, String dedupeKey, boolean withSound) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            boolean wasRunning = AutoRtpClient.CONFIG.enabled;
            // Makro wird IMMER gestoppt, auch wenn der Ton gerade stummgeschaltet ist
            AutoRtpClient.stopForAlarm();
            if (active) return; // läuft schon
            boolean muted = System.currentTimeMillis() < muteUntil;
            boolean duplicate = dedupeKey != null && !seen.add(dedupeKey);
            if (!withSound || muted || duplicate) {
                if (wasRunning && mc.player != null) {
                    say(mc, Text.literal("[Auto RTP] ").formatted(Formatting.GOLD)
                            .append(Text.literal(title + " – Makro gestoppt").formatted(Formatting.RED, Formatting.BOLD))
                            .append(Text.literal("\n" + info).formatted(Formatting.WHITE)));
                }
                return;
            }
            lastInfo = info;
            lastTitle = title;
            active = true;
            ticks = 0;
            if (mc.player != null) {
                say(mc, Text.literal("[Auto RTP] ").formatted(Formatting.GOLD)
                        .append(Text.literal(title + " – Makro gestoppt"
                                + (wasRunning ? "" : " (war schon aus)")).formatted(Formatting.RED, Formatting.BOLD))
                        .append(Text.literal("\n" + info).formatted(Formatting.WHITE))
                        .append(Text.literal("\nDrück J, um den Alarm zu beenden" + (AutoRtpClient.CONFIG.alarmSeconds > 0 ? " (endet sonst nach " + AutoRtpClient.CONFIG.alarmSeconds + " s)." : ".")).formatted(Formatting.GRAY)));
            }
            if (mc.inGameHud != null) {
                mc.inGameHud.setTitleTicks(0, 60, 10);
                mc.inGameHud.setTitle(Text.literal(title).formatted(Formatting.RED, Formatting.BOLD));
                mc.inGameHud.setSubtitle(Text.literal("Auto RTP gestoppt – J zum Quittieren").formatted(Formatting.GOLD));
            }
        });
    }

    public static void stop() {
        if (!active) return;
        active = false;
        muteUntil = System.currentTimeMillis() + AutoRtpClient.CONFIG.alarmMuteSeconds * 1000L;
        MinecraftClient.getInstance().getSoundManager().stopAll();
        if (MinecraftClient.getInstance().inGameHud != null) MinecraftClient.getInstance().inGameHud.clearTitle();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.inGameHud != null) {
            mc.inGameHud.setOverlayMessage(Text.literal("Alarm beendet").formatted(Formatting.GREEN), false);
        }
    }

    /** Test-Knopf im Menü. */
    public static void test() {
        muteUntil = 0;
        trigger("Test-Alarm " + System.currentTimeMillis());
    }

    // ---------- Ton (jeden Tick aufgerufen) ----------

    public static void tick(MinecraftClient mc) {
        if (!active) return;
        ticks++;
        int maxTicks = AutoRtpClient.CONFIG.alarmSeconds * 20;
        // J beendet den Alarm auch, wenn gerade ein Menü/Chat offen ist
        boolean jDown = org.lwjgl.glfw.GLFW.glfwGetKey(mc.getWindow().getHandle(), org.lwjgl.glfw.GLFW.GLFW_KEY_J)
                == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        if (mc.currentScreen != null && jDown && ticks > 10) {
            stop();
            return;
        }
        if (maxTicks > 0 && ticks > maxTicks) {
            stop();
            return;
        }
        float vol = 1.0f;
        // Sirene: alle 4 Ticks abwechselnd hoher und tiefer Ton, dazu jede Sekunde eine Glocke
        if (ticks % 4 == 0) {
            boolean high = (ticks / 4) % 2 == 0;
            play(mc, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), high ? 2.0f : 1.4f, vol);
            play(mc, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), high ? 2.0f : 1.4f, vol);
        }
        if (ticks % 20 == 1) {
            // Ausgetabbt: Minecraft in der Taskleiste blinken lassen
            if (!mc.isWindowFocused()) {
                try { org.lwjgl.glfw.GLFW.glfwRequestWindowAttention(mc.getWindow().getHandle()); } catch (Throwable ignored) {}
            }
            play(mc, SoundEvents.BLOCK_BELL_USE, 1.0f, vol);
            play(mc, SoundEvents.BLOCK_ANVIL_LAND, 1.6f, 0.6f);
        }
        // Titel stehen lassen, solange der Alarm läuft
        if (ticks % 60 == 0 && mc.inGameHud != null) {
            mc.inGameHud.setTitleTicks(0, 70, 10);
            mc.inGameHud.setTitle(Text.literal(lastTitle).formatted(Formatting.RED, Formatting.BOLD));
            mc.inGameHud.setSubtitle(Text.literal(lastInfo).formatted(Formatting.GOLD));
        }
    }

    private static void play(MinecraftClient mc, SoundEvent sound, float pitch, float volume) {
        // ui() = unabhängig von der Spielerposition (in 1.21.11 heißt master() jetzt ui())
        mc.getSoundManager().play(PositionedSoundInstance.ui(sound, pitch, volume));
    }
}
