package com.example;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public class ExampleModClient implements ClientModInitializer {

    // Vizual sozlamalar
    public static boolean showWatermark = true;
    public static boolean showTargetHud = true;
    public static boolean showTargetDot = true;

    public static KeyBinding openMenuKey;

    private static final KeyBinding.Category MENU_CATEGORY =
            KeyBinding.Category.create(Identifier.of("pulselite", "main"));

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    @Override
    public void onInitializeClient() {
        // RIGHT SHIFT tugmasini ro'yxatdan o'tkazish (1.21.11 format)
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pulselite.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                MENU_CATEGORY
        ));

        // Tugma bosilganda menyuni ochish
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                if (client.player != null) {
                    client.setScreen(new PulseMenuScreen());
                }
            }
        });

        // HUD elementlarini ro'yxatdan o'tkazish (1.21.11 format)
        HudElementRegistry.addLast(Identifier.of("pulselite", "hud"), this::renderHud);
    }

    private void renderHud(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;

        // 1. Watermark + FPS
        if (showWatermark) {
            String text = "PulseLite  |  " + client.getCurrentFps() + " FPS";
            int width = client.textRenderer.getWidth(text) + 12;
            context.fill(8, 8, 8 + width, 24, 0x99111118);
            context.fill(8, 8, 10, 24, 0xFF7B61FF);
            context.drawTextWithShadow(client.textRenderer, text, 14, 12, 0xFFFFFFFF);
        }

        // 2. Target HUD va nishon indikatori
        if (client.targetedEntity instanceof LivingEntity target && target.isAlive()) {
            int cx = context.getScaledWindowWidth() / 2;
            int cy = context.getScaledWindowHeight() / 2;

            if (showTargetDot) {
                context.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xAAFF4D6D);
            }

            if (showTargetHud) {
                renderTargetHud(context, client, target, cx + 18, cy - 22);
            }
        }
    }

    private void renderTargetHud(DrawContext context, MinecraftClient client, LivingEntity target, int x, int y) {
        int boxW = 164;
        int boxH = 74;

        float hp = target.getHealth();
        float maxHp = Math.max(1f, target.getMaxHealth());
        float ratio = MathHelper.clamp(hp / maxHp, 0f, 1f);
        float dist = client.player.distanceTo(target);

        // Qoramtir fon va ustki chiziq
        context.fill(x, y, x + boxW, y + boxH, 0xCC111118);
        context.fill(x, y, x + boxW, y + 2, 0xFF7B61FF);

        // Ism, masofa va HP
        String name = target.getName().getString();
        if (name.length() > 14) name = name.substring(0, 14) + "..";
        context.drawTextWithShadow(client.textRenderer, name, x + 6, y + 6, 0xFFFFFFFF);

        String info = String.format("%.1fm | %.1f HP", dist, hp);
        int infoW = client.textRenderer.getWidth(info);
        context.drawTextWithShadow(client.textRenderer, info, x + boxW - infoW - 6, y + 6, 0xFFCCCCDD);

        // HP chizig'i
        int barX = x + 6;
        int barY = y + 18;
        int barW = boxW - 12;
        int hpColor = ratio > 0.5f ? 0xFF4ADE80 : (ratio > 0.25f ? 0xFFFACC15 : 0xFFEF4444);
        context.fill(barX, barY, barX + barW, barY + 4, 0x55FFFFFF);
        context.fill(barX, barY, barX + (int) (barW * ratio), barY + 4, hpColor);

        // Zirh (Set) mustahkamligi
        int armorY = y + 27;
        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            ItemStack stack = target.getEquippedStack(ARMOR_SLOTS[i]);
            int slotX = x + 6 + (i * 38);

            if (!stack.isEmpty()) {
                context.drawItem(stack, slotX, armorY);
                if (stack.isDamageable()) {
                    int maxD = Math.max(1, stack.getMaxDamage());
                    int rem = maxD - stack.getDamage();
                    int pct = (int) Math.round((rem * 100.0) / maxD);
                    int durColor = pct > 50 ? 0xFF4ADE80 : (pct > 25 ? 0xFFFACC15 : 0xFFEF4444);
                    context.drawTextWithShadow(client.textRenderer, pct + "%", slotX + 17, armorY + 5, durColor);
                }
            } else {
                context.fill(slotX, armorY, slotX + 16, armorY + 16, 0x33FFFFFF);
                context.drawTextWithShadow(client.textRenderer, "-", slotX + 6, armorY + 4, 0xFF666677);
            }
        }

        // Qo'lidagi narsalar (asosiy qo'l va offhand)
        int handY = y + 50;
        drawHandItem(context, client, target.getMainHandStack(), x + 6, handY, "Qo'l:");
        drawHandItem(context, client, target.getOffHandStack(), x + 86, handY, "2:");
    }

    private void drawHandItem(DrawContext context, MinecraftClient client, ItemStack stack, int x, int y, String label) {
        context.drawTextWithShadow(client.textRenderer, label, x, y + 4, 0xFF9999AA);
        int iconX = x + client.textRenderer.getWidth(label) + 3;

        if (!stack.isEmpty()) {
            context.drawItem(stack, iconX, y);
            String countText = "x" + stack.getCount();
            context.drawTextWithShadow(client.textRenderer, countText, iconX + 18, y + 4, 0xFFFFFFFF);
        } else {
            context.drawTextWithShadow(client.textRenderer, "-", iconX + 4, y + 4, 0xFF666677);
        }
    }

    // RIGHT SHIFT menyusi (bindni almashtirish bilan)
    public static class PulseMenuScreen extends Screen {
        private boolean waitingForBind = false;
        private ButtonWidget bindButton;

        protected PulseMenuScreen() {
            super(Text.literal("PulseLite Visuals"));
        }

        @Override
        protected void init() {
            int cx = this.width / 2 - 100;
            int y = this.height / 2 - 55;

            addDrawableChild(ButtonWidget.builder(toggleText("Watermark & FPS", showWatermark), b -> {
                showWatermark = !showWatermark;
                b.setMessage(toggleText("Watermark & FPS", showWatermark));
            }).dimensions(cx, y, 200, 20).build());

            addDrawableChild(ButtonWidget.builder(toggleText("Target HUD", showTargetHud), b -> {
                showTargetHud = !showTargetHud;
                b.setMessage(toggleText("Target HUD", showTargetHud));
            }).dimensions(cx, y + 26, 200, 20).build());

            addDrawableChild(ButtonWidget.builder(toggleText("Target Dot", showTargetDot), b -> {
                showTargetDot = !showTargetDot;
                b.setMessage(toggleText("Target Dot", showTargetDot));
            }).dimensions(cx, y + 52, 200, 20).build());

            bindButton = addDrawableChild(ButtonWidget.builder(getBindText(), b -> {
                waitingForBind = true;
                b.setMessage(Text.literal("Menyu tugmasi: §e[tugma bosing]"));
            }).dimensions(cx, y + 78, 200, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Yopish"), b -> close())
                    .dimensions(cx, y + 108, 200, 20).build());
        }

        private Text toggleText(String label, boolean state) {
            return Text.literal(label + ": " + (state ? "§aON" : "§cOFF"));
        }

        private Text getBindText() {
            return Text.literal("Menyu tugmasi: §b" + openMenuKey.getBoundKeyLocalizedText().getString());
        }

        @Override
        public boolean keyPressed(KeyInput input) {
            if (waitingForBind) {
                if (input.isEscape()) {
                    waitingForBind = false;
                } else {
                    openMenuKey.setBoundKey(InputUtil.fromKeyCode(input));
                    KeyBinding.updateKeysByCode();
                    waitingForBind = false;
                }
                if (bindButton != null) {
                    bindButton.setMessage(getBindText());
                }
                return true;
            }
            return super.keyPressed(input);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            context.fill(0, 0, this.width, this.height, 0x66000000);
            context.fill(this.width / 2 - 115, this.height / 2 - 82,
                    this.width / 2 + 115, this.height / 2 + 86, 0xCC111118);
            context.drawCenteredTextWithShadow(this.textRenderer, this.title,
                    this.width / 2, this.height / 2 - 70, 0xFF7B61FF);
            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
