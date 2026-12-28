package com.example.supergamehelper.client.screen;

import com.example.supergamehelper.menu.AllayMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.Locale;

public class AllayScreen extends AbstractContainerScreen<AllayMenu> {
    private Button modeButton;
    private Button breakingButton;
    private Button filterButton;

    public AllayScreen(AllayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 229;
        inventoryLabelY = 136;
    }

    @Override
    protected void init() {
        super.init();
        modeButton = addButton(AllayMenu.BUTTON_MODE, 7, 17, 80, 16);
        breakingButton = addButton(AllayMenu.BUTTON_BREAKING, 89, 17, 80, 16);
        filterButton = addButton(AllayMenu.BUTTON_FILTER, 99, 34, 70, 13);
        updateLabels();
    }

    private Button addButton(int id, int x, int y, int width, int height) {
        return addRenderableWidget(Button.builder(Component.empty(),
                        button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, width, height)
                .build());
    }

    private static Component key(String name) {
        return Component.translatable("gui.supergamehelper." + name.toLowerCase(Locale.ROOT));
    }

    private void updateLabels() {
        modeButton.setMessage(key("mode_" + menu.workMode().name()));
        breakingButton.setMessage(key(menu.breakingAllowed() ? "breaking_on" : "breaking_off"));
        filterButton.setMessage(key("filter_" + menu.filterMode().name()));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateLabels();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFC6C6C6);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
            graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, key("filter"), 8, 37, 0x404040, false);
        graphics.drawString(font, key("backpack"), 8, 68, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
