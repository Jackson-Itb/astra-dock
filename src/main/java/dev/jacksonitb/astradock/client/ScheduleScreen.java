package dev.jacksonitb.astradock.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import dev.jacksonitb.astradock.network.SetSchedulePayload;
import dev.jacksonitb.astradock.schedule.PadSchedules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class ScheduleScreen extends Screen {
    private final BlockPos pos;
    private final List<String> stops = new ArrayList<>();
    private EditBox box;
    private boolean relayout;
    private boolean focusedOnce;

    public ScheduleScreen(BlockPos pos, String current) {
        super(Component.translatable("screen.astra_dock.schedule"));
        this.pos = pos;
        if (current != null && !current.isBlank()) {
            for (String line : current.split("\\R")) {
                String name = line.trim();
                if (!name.isEmpty() && stops.size() < PadSchedules.MAX_STOPS) {
                    stops.add(name);
                }
            }
        }
    }

    @Override
    protected void init() {
        layout();
    }

    @Override
    public void tick() {
        super.tick();
        if (relayout) {
            relayout = false;
            layout();
        }
    }

    private void layout() {
        String typed = box == null ? "" : box.getValue();
        clearWidgets();
        int y = height / 2 - 108;
        for (int i = 0; i < stops.size(); i++) {
            int index = i;
            addRenderableWidget(Button.builder(Component.literal((i + 1) + "  " + stops.get(i) + "  ×"), button -> remove(index))
                    .bounds(width / 2 - 110, y, 220, 16)
                    .build());
            y += 18;
        }
        box = new EditBox(font, width / 2 - 110, y, 150, 20, Component.translatable("screen.astra_dock.schedule"));
        box.setMaxLength(32);
        box.setValue(typed);
        addRenderableWidget(box);
        if (!focusedOnce) {
            setInitialFocus(box);
            focusedOnce = true;
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.astra_dock.schedule_add"), button -> addStop())
                .bounds(width / 2 + 44, y, 66, 20)
                .build());
        y += 26;
        addRenderableWidget(Button.builder(Component.translatable("screen.astra_dock.pad_save"), button -> save())
                .bounds(width / 2 - 102, y, 100, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("screen.astra_dock.pad_cancel"), button -> onClose())
                .bounds(width / 2 + 2, y, 100, 20)
                .build());
    }

    private void addStop() {
        String name = box.getValue().trim();
        if (name.isEmpty() || stops.size() >= PadSchedules.MAX_STOPS) {
            return;
        }
        for (String stop : stops) {
            if (stop.equalsIgnoreCase(name)) {
                box.setValue("");
                return;
            }
        }
        if (name.length() > 32) {
            name = name.substring(0, 32);
        }
        stops.add(name);
        box.setValue("");
        relayout = true;
    }

    private void remove(int index) {
        if (index >= 0 && index < stops.size()) {
            stops.remove(index);
            relayout = true;
        }
    }

    private void save() {
        PacketDistributor.sendToServer(new SetSchedulePayload(pos, String.join("\n", stops)));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (box != null && !box.getValue().isBlank()) {
                addStop();
            } else {
                save();
            }
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int top = height / 2 - 132;
        int bottom = height / 2 - 108 + stops.size() * 18 + 78;
        graphics.fill(width / 2 - 128, top, width / 2 + 128, bottom, 0xE0101418);
        graphics.drawCenteredString(font, title, width / 2, top + 8, 0xFFE7EEF2);
        graphics.drawCenteredString(font, Component.translatable("screen.astra_dock.schedule_hint"), width / 2, top + 20, 0xFF9AA7B2);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
