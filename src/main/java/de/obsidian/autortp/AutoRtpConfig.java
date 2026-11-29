package de.obsidian.autortp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Einstellungen, gespeichert in .minecraft/config/autortp.json */
public class AutoRtpConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("autortp.json");

    /** Sekunden zwischen zwei /rtp (1–120). */
    public int intervalSeconds = 10;
    /** Ticks warten, nachdem das Menü offen ist, bevor geklickt wird (20 Ticks = 1 s). */
    public int clickDelayTicks = 10;
    /** Befehl ohne Slash. */
    public String command = "rtp";
    /** Wort im Itemnamen, nach dem gesucht wird (Groß/Klein egal). */
    public String targetName = "overworld";
    /** Mit Taste L gelernter Klickpunkt relativ zur linken oberen Menüecke (-1 = keiner). */
    public double learnedX = -1;
    public double learnedY = -1;
    /** Mauszeiger sichtbar auf den Slot bewegen, bevor geklickt wird. */
    public boolean moveCursor = true;
    /** Rechtsklick (true) oder Linksklick (false). */
    public boolean rightClick = true;

    /** Bei "Activity Inspector: base detected" Makro stoppen und Alarm spielen. */
    public boolean alarmOnBase = true;
    /** Stoppen, sobald ein anderer Spieler geladen ist (wie bei Tracers sichtbar). */
    public boolean stopOnPlayer = true;
    /** Bei Spieler zusätzlich den Alarm spielen. */
    public boolean alarmOnPlayer = true;
    /** Alle diese Wörter müssen in der Meldung vorkommen (Groß/Klein egal). */
    public java.util.List<String> alarmRequired = new java.util.ArrayList<>(java.util.List.of("activity inspector"));
    /** Mindestens eines dieser Wörter muss zusätzlich vorkommen (deutsch und englisch). */
    public java.util.List<String> alarmTriggers = new java.util.ArrayList<>(java.util.List.of(
            "base detected", "base erkannt", "base gefunden", "base found",
            "spieler erkannt", "spieler gefunden", "player detected", "player found",
            "erkannt", "detected"));
    /** Alarmdauer in Sekunden, 0 = bis zum Quittieren mit J. */
    public int alarmSeconds = 30;
    /** Nach dem Quittieren so viele Sekunden keinen neuen Alarm (Activity Inspector meldet oft mehrfach). */
    public int alarmMuteSeconds = 60;

    /** Wird nicht gespeichert: nach jedem Spielstart aus. */
    public transient boolean enabled = false;

    public static AutoRtpConfig load() {
        try {
            if (Files.exists(FILE)) {
                try (Reader r = Files.newBufferedReader(FILE)) {
                    AutoRtpConfig c = GSON.fromJson(r, AutoRtpConfig.class);
                    if (c != null) return c.clamp();
                }
            }
        } catch (Exception e) {
            AutoRtpClient.LOGGER.warn("Konnte autortp.json nicht lesen, nutze Standardwerte", e);
        }
        AutoRtpConfig c = new AutoRtpConfig();
        c.save();
        return c;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) {
                GSON.toJson(clamp(), w);
            }
        } catch (Exception e) {
            AutoRtpClient.LOGGER.warn("Konnte autortp.json nicht speichern", e);
        }
    }

    private AutoRtpConfig clamp() {
        intervalSeconds = Math.max(1, Math.min(120, intervalSeconds));
        clickDelayTicks = Math.max(0, Math.min(40, clickDelayTicks));
        if (command == null || command.isBlank()) command = "rtp";
        if (command.startsWith("/")) command = command.substring(1);
        if (alarmRequired == null || alarmRequired.isEmpty())
            alarmRequired = new java.util.ArrayList<>(java.util.List.of("activity inspector"));
        if (alarmTriggers == null || alarmTriggers.isEmpty())
            alarmTriggers = new java.util.ArrayList<>(java.util.List.of("erkannt", "detected"));
        alarmSeconds = Math.max(0, Math.min(600, alarmSeconds));
        alarmMuteSeconds = Math.max(0, Math.min(3600, alarmMuteSeconds));
        if (targetName == null || targetName.isBlank()) targetName = "overworld";
        return this;
    }
}
