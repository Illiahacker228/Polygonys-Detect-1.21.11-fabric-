package dev.polygonys.detect.mixin;

import dev.polygonys.detect.Detector;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.world.damagesource.DamageTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class DamageMixin {
    @Inject(method = "handleDamageEvent", at = @At("TAIL"))
    private void polygonys$onDamage(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        if (packet.sourceType().is(DamageTypes.PLAYER_ATTACK)) {
            Detector.onMeleeHit(packet.sourceCauseId(), packet.entityId());
        }
    }
}
