package dev.donut.client.mixin;

import dev.donut.client.hudbars.BarHider;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.contextualbar.ExperienceBarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the experience bar with a black strip and hides its level number. */
@Mixin(ExperienceBarRenderer.class)
abstract class ExperienceBarHiderMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void donut$blackoutExperience(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (!BarHider.enabled()) return;
        int left = (graphics.guiWidth() - 182) / 2;
        int top = graphics.guiHeight() - 29;
        graphics.fill(left, top, left + 182, top + 5, 0xFF000000);
        ci.cancel();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void donut$hideExperienceLevel(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (BarHider.enabled()) ci.cancel();
    }
}
