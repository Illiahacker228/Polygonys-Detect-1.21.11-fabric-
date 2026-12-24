package dev.polygonys.detect.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.polygonys.detect.Detector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Draws the scores as separate lines above the player's name. */
@Mixin(AvatarRenderer.class)
public abstract class NameTagMixin {
    @Unique
    private boolean polygonys$drawing;

    @Shadow
    protected abstract void submitNameTag(AvatarRenderState state, PoseStack pose,
                                          SubmitNodeCollector collector, CameraRenderState camera);

    @Inject(method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At("TAIL"))
    private void polygonys$drawScores(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                      CameraRenderState camera, CallbackInfo ci) {
        if (polygonys$drawing || state.nameTag == null || Minecraft.getInstance().level == null) return;
        Entity entity = Minecraft.getInstance().level.getEntity(state.id);
        if (!(entity instanceof Player)) return;
        List<Component> lines = Detector.lines(entity.getUUID());
        if (lines.isEmpty()) return;

        Component name = state.nameTag;
        Component score = state.scoreText;
        double step = 9 * 1.15F * 0.025F;
        double height = score != null ? 2 * step : step;
        polygonys$drawing = true;
        state.scoreText = null;
        try {
            for (int i = lines.size() - 1; i >= 0; i--) {
                state.nameTag = lines.get(i);
                pose.pushPose();
                pose.translate(0.0, height, 0.0);
                submitNameTag(state, pose, collector, camera);
                pose.popPose();
                height += step;
            }
        } finally {
            state.nameTag = name;
            state.scoreText = score;
            polygonys$drawing = false;
        }
    }
}
