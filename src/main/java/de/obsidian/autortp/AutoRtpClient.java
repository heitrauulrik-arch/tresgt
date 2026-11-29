package de.obsidian.autortp;

import de.obsidian.autortp.mixin.GameOptionsAccessor;
import de.obsidian.autortp.mixin.HandledScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.util.Window;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AutoRtpClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("autortp");
    public static AutoRtpConfig CONFIG;

    private enum State { IDLE, WAITING_FOR_MENU, MOVING, RELEASE, CLICKED }

    private static KeyBinding toggleKey;
    private static KeyBinding settingsKey;

    private static State state = State.IDLE;
    private static int ticksSinceRtp = 0;   // zählt seit letztem /rtp
    private static int stateTicks = 0;      // zählt im aktuellen Zustand
    private static int menuOpenTicks = 0;   // wie lange das Menü schon offen ist

    private static double targetX, targetY; // Klickpunkt in GUI-Koordinaten
    private static boolean learnKeyWasDown = false;
    /** Ursprünglicher Wert von "Pause bei Fokusverlust", wird beim Ausschalten wiederhergestellt. */
    private static Boolean savedPauseOnLostFocus = null;
    private static boolean dumpedNames = false;

    private static final int MOVE_TICKS = 3;     // so lange liegt der Cursor auf dem Slot vor dem Klick
    private static final int MENU_TIMEOUT = 100; // 5 s auf das Menü warten
    private static final int CLOSE_AFTER = 20;   // Menü nach 1 s schließen, falls es offen bleibt

    @Override
    public void onInitializeClient() {
        CONFIG = AutoRtpConfig.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("autortp", "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autortp.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        settingsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autortp.settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(AutoRtpClient::tick);
    }

    public static void setEnabled(boolean on) {
        CONFIG.enabled = on;
        applyBackgroundMode(on);
        state = State.IDLE;
        // beim Einschalten sofort das erste /rtp senden
        ticksSinceRtp = on ? Integer.MAX_VALUE / 2 : 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.inGameHud != null) {
            mc.inGameHud.setOverlayMessage(Text.literal("Auto RTP: ")
                    .append(on ? Text.literal("AN").formatted(Formatting.GREEN)
                               : Text.literal("AUS").formatted(Formatting.RED)), false);
        }
    }

    /** Vom Base-Alarm aufgerufen: Makro sofort anhalten und ein offenes RTP-Menü schließen. */
    public static void stopForAlarm() {
        boolean wasWaiting = state != State.IDLE;
        CONFIG.enabled = false;
        applyBackgroundMode(false);
        state = State.IDLE;
        ticksSinceRtp = 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (wasWaiting && mc.player != null && mc.currentScreen instanceof HandledScreen<?>) {
            mc.player.closeHandledScreen();
        }
    }

    /**
     * Prüft alle geladenen Spieler – genau die, zu denen Tracers Linien zeichnen.
     * Gefunden: Makro stoppen, Name, Koordinaten und Entfernung melden.
     */
    private static boolean checkForPlayers(MinecraftClient mc) {
        if (mc.world == null) return false;
        for (AbstractClientPlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || other.getUuid().equals(mc.player.getUuid())) continue;
            if (!other.isAlive()) continue;
            int dist = (int) Math.round(Math.sqrt(other.squaredDistanceTo(mc.player)));
            String info = other.getName().getString() + " bei "
                    + other.getBlockX() + ", " + other.getBlockY() + ", " + other.getBlockZ()
                    + " (" + dist + " Blöcke)";
            BaseAlarm.triggerPlayer(info);
            return true;
        }
        return false;
    }

    /** Beim Einschalten: Minecraft soll beim Austabben NICHT ins Pausemenü gehen. */
    private static void applyBackgroundMode(boolean on) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options == null) return;
        GameOptionsAccessor opts = (GameOptionsAccessor) mc.options;
        if (on) {
            if (savedPauseOnLostFocus == null) savedPauseOnLostFocus = opts.autortp$getPauseOnLostFocus();
            opts.autortp$setPauseOnLostFocus(false);
        } else if (savedPauseOnLostFocus != null) {
            opts.autortp$setPauseOnLostFocus(savedPauseOnLostFocus);
            savedPauseOnLostFocus = null;
        }
    }

    private static void tick(MinecraftClient mc) {
        while (toggleKey.wasPressed()) {
            // J beendet zuerst einen laufenden Alarm, erst danach schaltet es wieder ein
            if (BaseAlarm.isActive()) BaseAlarm.stop();
            else setEnabled(!CONFIG.enabled);
        }
        BaseAlarm.tick(mc);
        while (settingsKey.wasPressed()) mc.setScreen(new AutoRtpScreen(mc.currentScreen));

        if (mc.player == null || mc.interactionManager == null || mc.getNetworkHandler() == null) {
            state = State.IDLE;
            return;
        }
        handleLearnKey(mc);

        if (!CONFIG.enabled) return;

        ticksSinceRtp++;
        stateTicks++;

        // Spieler in Reichweite? Dann sofort stehen bleiben, statt weiter zu teleportieren
        if (CONFIG.stopOnPlayer && checkForPlayers(mc)) return;

        // Ausgetabbt: ein Pausemenü (z. B. von vor dem Einschalten) einfach schließen
        if (!mc.isWindowFocused() && mc.currentScreen instanceof GameMenuScreen) {
            mc.setScreen(null);
        }

        switch (state) {
            case IDLE -> {
                // Pausieren, solange Chat, Pausemenü oder Einstellungen offen sind
                if (mc.currentScreen != null) return;
                if (ticksSinceRtp >= CONFIG.intervalSeconds * 20) {
                    mc.getNetworkHandler().sendChatCommand(CONFIG.command);
                    ticksSinceRtp = 0;
                    menuOpenTicks = 0;
                    enter(State.WAITING_FOR_MENU);
                }
            }
            case WAITING_FOR_MENU -> {
                if (mc.currentScreen instanceof HandledScreen<?> screen) {
                    menuOpenTicks++;
                    if (menuOpenTicks < CONFIG.clickDelayTicks) return; // Items laden lassen
                    double[] p = findTargetPoint(screen);
                    if (p != null) {
                        targetX = p[0];
                        targetY = p[1];
                        if (CONFIG.moveCursor) moveCursorTo(mc, targetX, targetY);
                        enter(State.MOVING);
                        return;
                    }
                }
                if (stateTicks > MENU_TIMEOUT) {
                    if (mc.currentScreen instanceof HandledScreen<?> screen) dumpSlotNames(mc, screen.getScreenHandler());
                    LOGGER.info("Kein RTP-Menü / kein Overworld-Feld gefunden, nächster Versuch beim nächsten Intervall");
                    enter(State.IDLE);
                }
            }
            case MOVING -> {
                if (!(mc.currentScreen instanceof HandledScreen<?> screen)) {
                    enter(State.IDLE);
                    return;
                }
                if (CONFIG.moveCursor) moveCursorTo(mc, targetX, targetY);
                if (stateTicks >= MOVE_TICKS) {
                    // echter Mausklick über das Menü – genau wie mit der Hand
                    Click click = new Click(targetX, targetY, new MouseInput(mouseButton(), 0));
                    screen.mouseClicked(click, false);
                    enter(State.RELEASE);
                }
            }
            case RELEASE -> {
                if (mc.currentScreen instanceof HandledScreen<?> screen) {
                    screen.mouseReleased(new Click(targetX, targetY, new MouseInput(mouseButton(), 0)));
                }
                enter(State.CLICKED);
            }
            case CLICKED -> {
                // Server schließt das Menü meist selbst; sonst nach kurzer Zeit schließen
                if (mc.currentScreen instanceof HandledScreen<?>) {
                    if (stateTicks >= CLOSE_AFTER) {
                        mc.player.closeHandledScreen();
                        enter(State.IDLE);
                    }
                } else {
                    enter(State.IDLE);
                }
            }
        }
    }

    private static void enter(State s) {
        state = s;
        stateTicks = 0;
    }

    private static int mouseButton() {
        return CONFIG.rightClick ? GLFW.GLFW_MOUSE_BUTTON_RIGHT : GLFW.GLFW_MOUSE_BUTTON_LEFT;
    }

    /**
     * Klickpunkt (GUI-Koordinaten) für "Overworld":
     * 1. mit L gelernte Mausposition
     * 2. Mitte aller Slots, deren Itemname "Overworld" enthält (= Mitte des Bildes)
     * 3. Standard: Mitte des linken 3x3-Blocks (Slot 10) – so wie im Random-Teleport-Menü
     */
    private static double[] findTargetPoint(HandledScreen<?> screen) {
        HandledScreenAccessor acc = (HandledScreenAccessor) screen;
        ScreenHandler handler = screen.getScreenHandler();

        if (CONFIG.learnedX >= 0 && CONFIG.learnedY >= 0) {
            return new double[]{acc.autortp$getX() + CONFIG.learnedX, acc.autortp$getY() + CONFIG.learnedY};
        }

        String wanted = CONFIG.targetName.toLowerCase();
        double sx = 0, sy = 0;
        int n = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory instanceof PlayerInventory) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;
            if (stack.getName().getString().toLowerCase().contains(wanted)) {
                sx += slot.x + 8;
                sy += slot.y + 8;
                n++;
            }
        }
        if (n > 0) {
            return new double[]{acc.autortp$getX() + sx / n, acc.autortp$getY() + sy / n};
        }

        int containerSlots = 0;
        for (Slot slot : handler.slots) if (!(slot.inventory instanceof PlayerInventory)) containerSlots++;
        if (containerSlots >= 27) {
            Slot center = handler.slots.get(10);
            return new double[]{acc.autortp$getX() + center.x + 8, acc.autortp$getY() + center.y + 8};
        }
        return null;
    }

    /** Echten Mauszeiger auf einen Punkt in GUI-Koordinaten setzen. */
    private static void moveCursorTo(MinecraftClient mc, double guiX, double guiY) {
        // Ausgetabbt: echte Maus NICHT anfassen, sonst springt dein Cursor im anderen Programm.
        // Der Klick selbst läuft trotzdem über das Menü und funktioniert auch im Hintergrund.
        if (!mc.isWindowFocused()) return;
        try {
            Window w = mc.getWindow();
            double rawX = guiX * w.getWidth() / (double) w.getScaledWidth();
            double rawY = guiY * w.getHeight() / (double) w.getScaledHeight();
            GLFW.glfwSetCursorPos(w.getHandle(), rawX, rawY);
        } catch (Throwable t) {
            LOGGER.warn("Cursor konnte nicht bewegt werden", t);
        }
    }

    /** Taste L im offenen Menü: aktuelle Mausposition als Overworld-Klickpunkt merken. */
    private static void handleLearnKey(MinecraftClient mc) {
        boolean down = GLFW.glfwGetKey(mc.getWindow().getHandle(), GLFW.GLFW_KEY_L) == GLFW.GLFW_PRESS;
        boolean pressed = down && !learnKeyWasDown;
        learnKeyWasDown = down;
        if (!pressed || !(mc.currentScreen instanceof HandledScreen<?> screen)) return;

        Window w = mc.getWindow();
        double guiX = mc.mouse.getX() * w.getScaledWidth() / (double) w.getWidth();
        double guiY = mc.mouse.getY() * w.getScaledHeight() / (double) w.getHeight();
        HandledScreenAccessor acc = (HandledScreenAccessor) screen;
        CONFIG.learnedX = guiX - acc.autortp$getX();
        CONFIG.learnedY = guiY - acc.autortp$getY();
        CONFIG.save();
        mc.player.sendMessage(Text.literal("[Auto RTP] ").formatted(Formatting.GOLD)
                .append(Text.literal("Klickpunkt gespeichert – hier wird ab jetzt geklickt.").formatted(Formatting.GREEN)), false);
    }

    /** Hilfe bei Problemen: einmal alle Itemnamen im Menü in den Chat schreiben. */
    private static void dumpSlotNames(MinecraftClient mc, ScreenHandler handler) {
        if (dumpedNames || mc.player == null) return;
        dumpedNames = true;
        StringBuilder sb = new StringBuilder("[Auto RTP] Overworld nicht gefunden. Halte die Maus im Menü auf die Mitte von Overworld und drück L. Slots: ");
        for (Slot slot : handler.slots) {
            if (slot.inventory instanceof PlayerInventory || slot.getStack().isEmpty()) continue;
            sb.append(slot.id).append('=').append(slot.getStack().getName().getString()).append("  ");
        }
        mc.player.sendMessage(Text.literal(sb.toString()).formatted(Formatting.YELLOW), false);
    }

    public static void resetLearnedSlot() {
        CONFIG.learnedX = -1;
        CONFIG.learnedY = -1;
        CONFIG.save();
    }
}
