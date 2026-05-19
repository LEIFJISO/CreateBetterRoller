package com.helloluckyhuang.betterroller.client;

import com.helloluckyhuang.betterroller.registry.ModItems;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.createmod.catnip.gui.element.GuiGameElement;
import org.lwjgl.glfw.GLFW;

public class RollerBlueprintNameScreen extends AbstractSimiScreen {
    private final RollerBlueprintAndQuillHandler handler;
    private final AllGuiTextures background;

    private EditBox nameField;
    private IconButton confirm;
    private IconButton abort;

    public RollerBlueprintNameScreen(RollerBlueprintAndQuillHandler handler) {
        super(Component.translatable("gui.betterroller.roller_blueprint_name.title"));
        this.handler = handler;
        this.background = AllGuiTextures.SCHEMATIC_PROMPT;
    }

    @Override
    public void init() {
        setWindowSize(background.getWidth(), background.getHeight());
        super.init();

        int x = guiLeft;
        int y = guiTop + 2;

        this.nameField = new EditBox(this.font, x + 49, y + 26, 131, 10, CommonComponents.EMPTY);
        this.nameField.setTextColor(-1);
        this.nameField.setTextColorUneditable(-1);
        this.nameField.setBordered(false);
        this.nameField.setMaxLength(64);
        this.nameField.setFocused(true);
        this.addRenderableWidget(this.nameField);
        this.setFocused(this.nameField);

        abort = new IconButton(x + 7, y + 53, AllIcons.I_TRASH);
        abort.withCallback(() -> {
            handler.discard();
            onClose();
        });
        abort.setToolTip(Component.translatable("gui.betterroller.roller_blueprint_name.discard"));
        this.addRenderableWidget(abort);

        confirm = new IconButton(x + 158, y + 53, AllIcons.I_CONFIRM);
        confirm.withCallback(this::save);
        confirm.setToolTip(Component.translatable("gui.betterroller.roller_blueprint_name.save"));
        this.addRenderableWidget(confirm);
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = guiLeft;
        int y = guiTop;

        background.render(graphics, x, y);
        graphics.drawString(font, title, x + (background.getWidth() - 8 - font.width(title)) / 2,
                y + 4, 0x505050, false);

        GuiGameElement.of(ModItems.ROLLER_BLUEPRINT.get().getDefaultInstance())
                .at(x + 22, y + 24, 0)
                .render(graphics);

        GuiGameElement.of(ModItems.ROLLER_BLUEPRINT_AND_QUILL.get().getDefaultInstance())
                .scale(3)
                .at(x + background.getWidth() + 6, y + background.getHeight() - 38, -200)
                .render(graphics);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void save() {
        String name = this.nameField.getValue().trim();
        handler.saveSchematic(name);
        onClose();
    }
}
