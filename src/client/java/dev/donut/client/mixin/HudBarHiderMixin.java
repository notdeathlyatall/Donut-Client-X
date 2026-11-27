package dev.donut.client.mixin;

import dev.donut.client.hudbars.BarHider;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Paints the vanilla heart and hunger rows black instead of drawing their icons. */
@Mixin(Gui.class)
abstract class HudBarHiderMixin {
    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void donut$blackoutHearts(GuiGraphics graphics, Player player, int x, int y, int health,
                                      int maxHealth, float absorption, int heartCount, int rowSpacing,
                                      int rows, boolean blinking, CallbackInfo ci) {
        if (!BarHider.enabled()) return;
        // Vanilla anchors the bottom heart row at the hotbar's left edge.
        int left = graphics.guiWidth() / 2 - 91;
        int top = graphics.guiHeight() - 39;
        int drawnRows = Math.max(1, Mth.ceil((player.getMaxHealth() + player.getAbsorptionAmount()) / 2.0F / 10.0F));
        graphics.fill(left, top - (drawnRows - 1) * 10, left + 81, top + 9, 0xFF000000);
        ci.cancel();
    }

    @Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
    private void donut$blackoutHunger(GuiGraphics graphics, Player player, int x, int y, CallbackInfo ci) {
        if (!BarHider.enabled()) return;
        // Hunger icons grow leftwards from the hotbar's right edge.
        int right = graphics.guiWidth() / 2 + 91;
        int top = graphics.guiHeight() - 39;
        graphics.fill(right - 81, top, right, top + 9, 0xFF000000);
        ci.cancel();
    }
}
