package br.thexerex;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec.*;
import static br.thexerex.Settings.*;

final class HorrorScreen extends Screen {
    private final Screen parent;
    private final boolean localHost;
    private final List<Page> pages = new ArrayList<>();
    private int page;

    private record Page(String name, List<ConfigValue<?>> options) {}

    HorrorScreen(Screen parent) {
        super(Component.literal("The Xerex"));
        this.parent = parent;
        var mc = Minecraft.getInstance();
        localHost = mc.getConnection() == null || mc.hasSingleplayerServer();
        pages.add(new Page("client", List.of(VOLUME, JUMPS, DISTORT, LIGHT, FLASH, INTENSE, ATMOSPHERE, PARTY_JUMPS, PHANTOMS)));
        pages.add(new Page("voice", List.of(VOICE, VOICE_VOLUME, SPATIAL, SYNC, CAPTIONS, EFFECTS, LISTEN)));
        pages.add(new Page("caseLocal",List.of(STORY_VOLUME,STORY_VISUAL,STORY_JUMPS,STORY_NEWS,ORIGIN_VOLUME,ORIGIN_JUMPS,ORIGIN_FX,ORIGIN_NEWS)));
        if (localHost) {
            pages.add(new Page("origins",List.of(LATE,ORIGIN_RATE,TRIAL,AFTER)));
            pages.add(new Page("party", List.of(GROUP,PRIVATE,IMITATE,COPIES,PRESSURE,CHASE,LIMIT,SHARE,RELAY,CHORUS)));
            pages.add(new Page("caseWorld",List.of(STRUCTURES,STORY_RATE,STORY_FEAR)));
            pages.add(new Page("world", List.of(INTENSITY, FREQUENCY, DIFFICULTY, SPEED, SCARES,
                    RECORDING, RATE, MIN_MINUTES, MAX_MINUTES)));
            pages.add(new Page("mind", List.of(ADAPT, COMPANION, CORRUPT, CLIPS, RARE, TENSION, PURSUIT)));
            var events = new ArrayList<ConfigValue<?>>(Settings.events.values());
            for (int i = 0; i < events.size(); i += 10)
                pages.add(new Page("events", events.subList(i, Math.min(i+10, events.size()))));
        }
    }

    private static Component label(String key) { return Component.translatable("thexerex.menu." + key); }

    @Override protected void init() {
        // Opening directly with X bypasses Minecraft.pauseGame. setScreen(null) resumes the mixer.
        var server = minecraft.getSingleplayerServer();
        if (parent == null && server != null && !server.isPublished()) minecraft.getSoundManager().pause();
        int left = width/2 - 151;
        int top = height/2 - 55;
        var options = pages.get(page).options();
        for (int i = 0; i < options.size(); i++) {
            var option = options.get(i);
            int x = left + i%2*154, y = top + i/2*22;
            if (option instanceof BooleanValue flag) {
                addRenderableWidget(Button.builder(toggleLabel(flag), b -> {
                    flag.set(!flag.get());
                    b.setMessage(toggleLabel(flag));
                }).bounds(x,y,148,20).build());
            } else addRenderableWidget(new Slider(x, y, option));
        }
        int y = top+116;
        button("<", left, y, 28, () -> move(-1));
        button(">", left+274, y, 28, () -> move(1));
        addRenderableWidget(Button.builder(label("reset"), b -> {
            options.forEach(HorrorScreen::reset);
            rebuildWidgets();
        }).bounds(left+32,y,140,20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(left+176,y,94,20).build());
    }

    private void button(String text, int x, int y, int w, Runnable click) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> click.run()).bounds(x,y,w,20).build());
    }

    private void move(int delta) {
        page = Math.floorMod(page + delta, pages.size());
        rebuildWidgets();
    }

    private static <T> void reset(ConfigValue<T> option) { option.set(option.getDefault()); }

    private static Component toggleLabel(BooleanValue flag) {
        return CommonComponents.optionStatus(label(String.join(".", flag.getPath())), flag.get());
    }

    @Override public void onClose() {
        CLIENT.save();
        if (localHost) COMMON.save();
        minecraft.setScreen(parent);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int x = width/2, y = height/2;
        g.fill(x-156,y-85,x+156,y+86,0xbb120e12);
        g.fill(x-156,y-85,x+156,y-83,0xffa33230);
        g.drawCenteredString(font, title, x,y-80,0xffc2a0);
        g.drawCenteredString(font, label(pages.get(page).name()).copy().append("  " + (page+1) + "/" + pages.size()),
                x,y-68,0xffffff);
        super.render(g, mouseX, mouseY, partial);
    }

    private static final class Slider extends AbstractSliderButton {
        private final ConfigValue<?> option;
        private final double low, high;

        Slider(int x, int y, ConfigValue<?> option) {
            super(x,y,148,20, Component.empty(),0);
            this.option = option;
            low = option instanceof IntValue ? 1 : option == DIFFICULTY ? .25 :
                    option == SPEED || option == INTENSITY || option == RATE ? .1 : 0;
            high = option == LATE || option == ORIGIN_RATE ? 3 : option == TRIAL || option == AFTER ? 2 : option == LIMIT ? 24 : option == COPIES ? 4 : option == PRESSURE ? 3 : option instanceof IntValue ? 240 : option == SPEED ? 20 : option == RATE ? 5 :
                    option == DIFFICULTY || option == STRUCTURES || option == STORY_RATE || option == STORY_FEAR ? 2 : option == INTENSITY || option == TENSION || option == PURSUIT ? 3 : option == FREQUENCY || option == RARE ? 4 : 1;
            value = (((Number)option.get()).doubleValue() - low) / (high-low);
            updateMessage();
        }

        @Override protected void updateMessage() {
            String number = option instanceof IntValue ? option.get().toString() :
                    String.format(Locale.ROOT, "%.2f", option.get());
            setMessage(label(option.getPath().get(0)).copy().append("  " + number));
        }

        @Override protected void applyValue() {
            double raw = low + value*(high-low);
            if (option instanceof IntValue n) n.set((int)Math.round(raw));
            if (option instanceof DoubleValue n) n.set(Math.round(raw*100)/100.);
        }
    }
}
