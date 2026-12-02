package dev.jacksonitb.astradock.client;

import org.lwjgl.glfw.GLFW;

import dev.jacksonitb.astradock.network.SetPadNamePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class PadNameScreen extends Screen {
    private final BlockPos pos;
    private final String current;
    private EditBox box;

    public PadNameScreen(BlockPos pos, String current) {
        super(Component.translatable("screen.astra_dock.pad_name"));
        this.pos = pos;
        this.current = current;
    }

    @Override
    protected void init() {
        box = new EditBox(font, width / 2 - 100, height / 2 - 8, 200, 20, Component.translatable("screen.astra_dock.pad_name"));
        box.setMaxLength(32);
        box.setValue(current);
        box.setResponder(text -> {});
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.translatable("screen.astra_dock.pad_save"), button -> save())
                .bounds(width / 2 - 102, height / 2 + 20, 100, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("screen.astra_dock.pad_cancel"), button -> onClose())
                .bounds(width / 2 + 2, height / 2 + 20, 100, 20)
                .build());
    }

    private void save() {
        PacketDistributor.sendToServer(new SetPadNamePayload(pos, box.getValue()));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(width / 2 - 120, height / 2 - 42, width / 2 + 120, height / 2 + 48, 0xE0101418);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 30, 0xFFE7EEF2);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
