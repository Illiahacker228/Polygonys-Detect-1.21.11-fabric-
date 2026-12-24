package dev.polygonys.detect.mixin;

import dev.polygonys.detect.Detector;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class NameTagMixin {
    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void polygonys$addScore(Entity entity, CallbackInfoReturnable<Component> cir) {
        if (!(entity instanceof Player) || cir.getReturnValue() == null) return;
        String label = Detector.label(entity.getUUID());
        if (label != null) {
            cir.setReturnValue(cir.getReturnValue().copy()
                    .append(Component.literal(" " + label).withStyle(ChatFormatting.YELLOW)));
        }
    }
}
