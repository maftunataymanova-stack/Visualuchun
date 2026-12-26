package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class ExampleModClient implements ClientModInitializer {

    // Vizual sozlamalar
    public static boolean showWatermark = true;
    public static boolean showTargetHud = true;
    public static boolean showTargetDot = true;

    public static KeyMapping openMenuKey;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    @Override
    public void onInitializeClient() {
        // RIGHT SHIFT tugmasini ro'yxatdan o'tkazish (1.21.11 Mojmap)
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.pulselite.menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
        ));

        // Tugma bosilganda menyuni ochish
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                if (client.player != null) {
                    client.setScreen(new PulseMenuScreen());
                }
            }
        });

        // HUD elementlarini ro'yxatdan o'tkazish
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pulselite", "hud"), this::renderHud);
    }

    private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        // 1. Watermark + FPS
        if (showWatermark) {
            String text = "PulseLite  |  " + mc.getFps() + " FPS";
            int width = mc.font.width(text) + 12;
            graphics.fill(8, 8, 8 + width, 24, 0x99111118);
            graphics.fill(8, 8, 10, 24, 0xFF7B61FF);
            graphics.drawString(mc.font, text, 14, 12, 0xFFFFFFFF, true);
        }

        // 2. Target HUD va nishon indikatori
        if (mc.crosshairPickEntity instanceof LivingEntity target && target.isAlive()) {
            int cx = graphics.guiWidth() / 2;
            int cy = graphics.guiHeight() / 2;

            if (showTargetDot) {
                graphics.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xAAFF4D6D);
            }

            if (showTargetHud) {
                renderTargetHud(graphics, mc, target, cx + 18, cy - 22);
            }
        }
    }

    private void renderTargetHud(GuiGraphics graphics, Minecraft mc, LivingEntity target, int x, int y) {
        int boxW = 164;
        int boxH = 74;

        float hp = target.getHealth();
        float maxHp = Math.max(1f, target.getMaxHealth());
        float ratio = Mth.clamp(hp / maxHp, 0f, 1f);
        float dist = mc.player.distanceTo(target);

        // Qoramtir fon va ustki chiziq
        graphics.fill(x, y, x + boxW, y + boxH, 0xCC111118);
        graphics.fill(x, y, x + boxW, y + 2, 0xFF7B61FF);

        // Ism, masofa va HP
        String name = target.getName().getString();
        if (name.length() > 14) name = name.substring(0, 14) + "..";
        graphics.drawString(mc.font, name, x + 6, y + 6, 0xFFFFFFFF, true);

        String info = String.format("%.1fm | %.1f HP", dist, hp);
        int infoW = mc.font.width(info);
        graphics.drawString(mc.font, info, x + boxW - infoW - 6, y + 6, 0xFFCCCCDD, true);

        // HP chizig'i
        int barX = x + 6;
        int barY = y + 18;
        int barW = boxW - 12;
        int hpColor = ratio > 0.5f ? 0xFF4ADE80 : (ratio > 0.25f ? 0xFFFACC15 : 0xFFEF4444);
        graphics.fill(barX, barY, barX + barW, barY + 4, 0x55FFFFFF);
        graphics.fill(barX, barY, barX + (int) (barW * ratio), barY + 4, hpColor);

        // Zirh (Set) mustahkamligi
        int armorY = y + 27;
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            ItemStack stack = target.getItemBySlot(ARMOR_SLOTS[i]);
            int slotX = x + 6 + (i * 38);

            if (!stack.isEmpty()) {
                graphics.renderItem(stack, slotX, armorY);
                if (stack.isDamageableItem()) {
                    int maxD = Math.max(1, stack.getMaxDamage());
                    int rem = maxD - stack.getDamageValue();
                    int pct = (int) Math.round((rem * 100.0) / maxD);
                    int durColor = pct > 50 ? 0xFF4ADE80 : (pct > 25 ? 0xFFFACC15 : 0xFFEF4444);
                    graphics.drawString(mc.font, pct + "%", slotX + 17, armorY + 5, durColor, true);
                }
            } else {
                graphics.fill(slotX, armorY, slotX + 16, armorY + 16, 0x33FFFFFF);
                graphics.drawString(mc.font, "-", slotX + 6, armorY + 4, 0xFF666677, true);
            }
        }

        // Qo'lidagi narsalar (asosiy qo'l va offhand)
        int handY = y + 50;
        drawHandItem(graphics, mc, target.getMainHandItem(), x + 6, handY, "Qo'l:");
        drawHandItem(graphics, mc, target.getOffhandItem(), x + 86, handY, "2:");
    }

    private void drawHandItem(GuiGraphics graphics, Minecraft mc, ItemStack stack, int x, int y, String label) {
        graphics.drawString(mc.font, label, x, y + 4, 0xFF9999AA, true);
        int iconX = x + mc.font.width(label) + 3;

        if (!stack.isEmpty()) {
            graphics.renderItem(stack, iconX, y);
            String countText = "x" + stack.getCount();
            graphics.drawString(mc.font, countText, iconX + 18, y + 4, 0xFFFFFFFF, true);
        } else {
            graphics.drawString(mc.font, "-", iconX + 4, y + 4, 0xFF666677, true);
        }
    }

    // RIGHT SHIFT menyusi (bindni almashtirish bilan)
    public static class PulseMenuScreen extends Screen {
        private boolean waitingForBind = false;
        private Button bindButton;

        protected PulseMenuScreen() {
            super(Component.literal("PulseLite Visuals"));
        }

        @Override
        protected void init() {
            int cx = this.width / 2 - 100;
            int y = this.height / 2 - 55;

            addRenderableWidget(Button.builder(toggleText("Watermark & FPS", showWatermark), b -> {
                showWatermark = !showWatermark;
                b.setMessage(toggleText("Watermark & FPS", showWatermark));
            }).bounds(cx, y, 200, 20).build());

            addRenderableWidget(Button.builder(toggleText("Target HUD", showTargetHud), b -> {
                showTargetHud = !showTargetHud;
                b.setMessage(toggleText("Target HUD", showTargetHud));
            }).bounds(cx, y + 26, 200, 20).build());

            addRenderableWidget(Button.builder(toggleText("Target Dot", showTargetDot), b -> {
                showTargetDot = !showTargetDot;
                b.setMessage(toggleText("Target Dot", showTargetDot));
            }).bounds(cx, y + 52, 200, 20).build());

            bindButton = addRenderableWidget(Button.builder(getBindText(), b -> {
                waitingForBind = true;
                b.setMessage(Component.literal("Menyu tugmasi: §e[tugma bosing]"));
            }).bounds(cx, y + 78, 200, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Yopish"), b -> onClose())
                    .bounds(cx, y + 108, 200, 20).build());
        }

        private Component toggleText(String label, boolean state) {
            return Component.literal(label + ": " + (state ? "§aON" : "§cOFF"));
        }

        private Component getBindText() {
            return Component.literal("Menyu tugmasi: §b" + openMenuKey.getTranslatedKeyMessage().getString());
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (waitingForBind) {
                if (event.isEscape()) {
                    waitingForBind = false;
                } else {
                    openMenuKey.setKey(InputConstants.getKey(event));
                    KeyMapping.resetMapping();
                    waitingForBind = false;
                }
                if (bindButton != null) {
                    bindButton.setMessage(getBindText());
                }
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, this.width, this.height, 0x66000000);
            graphics.fill(this.width / 2 - 115, this.height / 2 - 82,
                    this.width / 2 + 115, this.height / 2 + 86, 0xCC111118);
            graphics.drawCenteredString(this.font, this.title,
                    this.width / 2, this.height / 2 - 70, 0xFF7B61FF);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
