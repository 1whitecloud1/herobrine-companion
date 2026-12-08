package com.whitecloud233.modid.herobrine_companion.compat.mixin.epicfight;

import com.whitecloud233.modid.herobrine_companion.client.echo.EchoBowClientInput;
import com.whitecloud233.modid.herobrine_companion.compat.safety.CompatSafety;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.client.input.InputManager;
import yesman.epicfight.api.client.input.action.EpicFightInputAction;

/** Transfers only bow attack/guard inputs; dodge, movement, lock-on and mode switching remain in EF. */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.ControlEngine", remap = false)
public abstract class EchoBowInputMixin {
    @Shadow private boolean attackLightPressToggle;
    @Shadow private boolean weaponInnatePressToggle;
    @Shadow private int weaponInnatePressCounter;
    @Shadow public abstract void releaseAllServedKeys();
    @Unique private boolean echo$owned;

    @Inject(method = "handleEpicFightKeyMappings", at = @At("HEAD"))
    private void echo$input(CallbackInfo ci) {
        boolean owns = CompatSafety.allowed("epicfight") && EchoBowClientInput.ownsEpicInput();
        if (owns) {
            if (!echo$owned) releaseAllServedKeys();
            attackLightPressToggle = false; weaponInnatePressToggle = false; weaponInnatePressCounter = 0;
            InputManager.triggerOnPress(EpicFightInputAction.ATTACK, EchoBowClientInput::epicAttack);
        }
        echo$owned = owns;
    }
    @Inject(method = {"maybeAttack", "handleSeparateWeaponInnateSkill", "maybeGuard"}, at = @At("HEAD"), cancellable = true)
    private void echo$blockMelee(CallbackInfo ci) {
        if (CompatSafety.allowed("epicfight") && EchoBowClientInput.ownsEpicInput()) ci.cancel();
    }
}
