package net.minced.client.mixin;

import net.minced.client.MincedClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Надевает плащ на вашего персонажа (видите его только вы). */
@Mixin(AbstractClientPlayer.class)
public class CapeMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void minced$cape(CallbackInfoReturnable<PlayerSkin> cir) {
		if ((Object) this != Minecraft.getInstance().player) return;
		PlayerSkin skin = cir.getReturnValue();
		cir.setReturnValue(new PlayerSkin(skin.body(),
				new ClientAsset.ResourceTexture(MincedClient.id("cape/star")),
				skin.elytra(), skin.model(), skin.secure()));
	}
}
