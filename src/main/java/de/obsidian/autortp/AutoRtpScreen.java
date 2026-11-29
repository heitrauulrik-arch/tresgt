package de.obsidian.autortp;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Einstellungsmenü: An/Aus, Sekundenregler, Klick-Verzögerung, Rechts/Links-Klick. */
public class AutoRtpScreen extends Screen {
    private static final int MIN_SEC = 1, MAX_SEC = 120;
    private static final int MAX_DELAY = 40;

    private final Screen parent;

    public AutoRtpScreen(Screen parent) {
        super(Text.literal("Auto RTP"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        AutoRtpConfig cfg = AutoRtpClient.CONFIG;
        int w = 240, x = width / 2 - w / 2, y = height / 2 - 112;

        addDrawableChild(ButtonWidget.builder(toggleText(), b -> {
            AutoRtpClient.setEnabled(!cfg.enabled);
            b.setMessage(toggleText());
        }).dimensions(x, y, w, 20).build());

        addDrawableChild(new SliderWidget(x, y + 26, w, 20, Text.empty(),
                (cfg.intervalSeconds - MIN_SEC) / (double) (MAX_SEC - MIN_SEC)) {
            { updateMessage(); }
            @Override protected void updateMessage() {
                setMessage(Text.literal("Intervall: " + secondsFromValue() + " s"));
            }
            @Override protected void applyValue() {
                cfg.intervalSeconds = secondsFromValue();
            }
            private int secondsFromValue() {
                return MIN_SEC + (int) Math.round(value * (MAX_SEC - MIN_SEC));
            }
        });

        addDrawableChild(new SliderWidget(x, y + 52, w, 20, Text.empty(),
                cfg.clickDelayTicks / (double) MAX_DELAY) {
            { updateMessage(); }
            @Override protected void updateMessage() {
                int t = ticksFromValue();
                setMessage(Text.literal(String.format("Klick-Verzögerung: %.2f s", t / 20.0)));
            }
            @Override protected void applyValue() {
                cfg.clickDelayTicks = ticksFromValue();
            }
            private int ticksFromValue() {
                return (int) Math.round(value * MAX_DELAY);
            }
        });

        addDrawableChild(ButtonWidget.builder(clickText(), b -> {
            cfg.rightClick = !cfg.rightClick;
            b.setMessage(clickText());
        }).dimensions(x, y + 78, w, 20).build());

        addDrawableChild(ButtonWidget.builder(alarmText(), b -> {
            cfg.alarmOnBase = !cfg.alarmOnBase;
            b.setMessage(alarmText());
        }).dimensions(x, y + 104, w, 20).build());

        addDrawableChild(ButtonWidget.builder(testText(), b -> {
            if (BaseAlarm.isActive()) BaseAlarm.stop(); else BaseAlarm.test();
            b.setMessage(testText());
        }).dimensions(x, y + 130, w, 20).build());

        addDrawableChild(ButtonWidget.builder(slotText(), b -> {
            AutoRtpClient.resetLearnedSlot();
            b.setMessage(slotText());
        }).dimensions(x, y + 156, w, 20).build());

        addDrawableChild(ButtonWidget.builder(playerText(), b -> {
            cfg.stopOnPlayer = !cfg.stopOnPlayer;
            b.setMessage(playerText());
        }).dimensions(x, y + 182, w, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Fertig"), b -> close())
                .dimensions(x, y + 214, w, 20).build());
    }

    private Text toggleText() {
        boolean on = AutoRtpClient.CONFIG.enabled;
        return Text.literal("Auto RTP: ").append(on
                ? Text.literal("AN").formatted(Formatting.GREEN)
                : Text.literal("AUS").formatted(Formatting.RED));
    }

    private Text alarmText() {
        boolean on = AutoRtpClient.CONFIG.alarmOnBase;
        return Text.literal("Bei Base: Stopp + Alarm: ").append(on
                ? Text.literal("AN").formatted(Formatting.GREEN)
                : Text.literal("AUS").formatted(Formatting.RED));
    }

    private Text playerText() {
        boolean on = AutoRtpClient.CONFIG.stopOnPlayer;
        return Text.literal("Bei Spieler (Tracers): Stopp + Alarm: ").append(on
                ? Text.literal("AN").formatted(Formatting.GREEN)
                : Text.literal("AUS").formatted(Formatting.RED));
    }

    private Text slotText() {
        boolean learned = AutoRtpClient.CONFIG.learnedX >= 0;
        return Text.literal(learned ? "Klickpunkt gelernt (zurücksetzen)" : "Klickpunkt: automatisch (L im Menü = lernen)");
    }

    private Text testText() {
        return Text.literal(BaseAlarm.isActive() ? "Alarm stoppen" : "Alarm testen");
    }

    private Text clickText() {
        return Text.literal("Klickart: " + (AutoRtpClient.CONFIG.rightClick ? "Rechtsklick" : "Linksklick"));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 128, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Befehl: /" + AutoRtpClient.CONFIG.command + "  •  Ziel: \"" + AutoRtpClient.CONFIG.targetName + "\""),
                width / 2, height / 2 + 138, 0xFFAAAAAA);
    }

    @Override
    public void close() {
        AutoRtpClient.CONFIG.save();
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
