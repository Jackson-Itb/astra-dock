package dev.jacksonitb.astradock.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

public class LogScreen extends Screen {
    private final List<Component> lines = new ArrayList<>();

    public LogScreen(String body) {
        super(Component.translatable("screen.astra_dock.log"));
        if (body == null || body.isBlank()) {
            lines.add(Component.translatable("screen.astra_dock.log_empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        for (String row : body.split("\\R")) {
            int tab = row.indexOf('\t');
            String color = tab < 0 ? "" : row.substring(0, tab);
            String text = tab < 0 ? row : row.substring(tab + 1);
            if (text.isEmpty()) {
                continue;
            }
            ChatFormatting formatting = ChatFormatting.getByName(color);
            MutableComponent line = Component.literal(text);
            lines.add(formatting == null ? line : line.withStyle(formatting));
        }
        if (lines.isEmpty()) {
            lines.add(Component.translatable("screen.astra_dock.log_empty").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("screen.astra_dock.pad_cancel"), button -> onClose())
                .bounds(width / 2 - 40, height - 28, 80, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(16, 8, width - 16, height - 36, 0xE0101418);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 16, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.astra_dock.log_hint"), width / 2, 30, 0x88AAAA);
        int y = 48;
        int max = Math.max(40, width - 40);
        for (Component line : lines) {
            for (FormattedCharSequence sequence : font.split(line, max)) {
                if (y > height - 40) {
                    return;
                }
                graphics.drawString(font, sequence, 20, y, 0xFFFFFF);
                y += 12;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
