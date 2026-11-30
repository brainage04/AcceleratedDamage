package io.github.brainage04.accelerateddamage.mixin.entity.attack.goal;

import io.github.brainage04.accelerateddamage.util.VirtualTime;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Item use that is a weapon's own timer, for every entity, players included: bow draw, crossbow
 * charge, a trident's hold and a kinetic (spear) weapon's charge. Advancing the use countdown makes
 * {@code getTicksUsingItem()} count virtual ticks, so bow power ({@code BowItem.getPowerForTime}),
 * crossbow charge ({@code CrossbowItem.getChargeDuration}), a trident's 10-tick minimum ({@code
 * TridentItem.java:65}) and a spear's delay and damage windows ({@code
 * KineticWeapon.damageEntities}) come out right for goal, brain and player users alike. Drinking,
 * eating and shields keep vanilla item-use speed, and so does a Riptide trident: the client
 * releases and launches it with its own use count (the server only starts the spin, {@code
 * MultiPlayerGameMode.java:524-527}), so a release the server accepted early would spin the player
 * in place.
 *
 * <p>The mod is server-side, so the client keeps counting vanilla ticks: the first-person trident
 * pull-back ({@code FirstPersonHandsAndItemsRenderer.java:504-515}) and the spear's arm animation
 * ({@code SpearAnimations.java:34-36}) play at vanilla speed. The server throws the trident when it
 * receives the release. A spear's damage window ends a tenth as late, but a player's use of the
 * spear goes on until release, as in vanilla ({@code Item.java:325-330}: 72000 ticks); only a mob
 * stops its charge, through the engagement count of its goal or behaviour ({@link
 * SpearUseGoalMixin}, {@code SpearAttackMixin}).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityItemUseMixin {
    @Shadow protected ItemStack useItem;

    @Shadow protected int useItemRemaining;

    @Unique private ItemStack acceleratedDamage$decidedStack;

    @Unique private ItemEnchantments acceleratedDamage$decidedEnchantments;

    @Unique private boolean acceleratedDamage$decidedTimer;

    /**
     * Item-use countdown {@code useItemRemaining} ({@code --useItemRemaining == 0}): the read
     * feeding the decrement is lowered by a further 9. From a positive value it stops at 1, so the
     * countdown still lands on 0 exactly; past 0 (held longer than the use duration) it keeps
     * going.
     */
    @Redirect(
            method = "updateUsingItem",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/world/entity/LivingEntity;useItemRemaining:I",
                            opcode = Opcodes.GETFIELD))
    private int acceleratedDamage$useWeaponFaster(LivingEntity self) {
        if (!VirtualTime.isEnabled(self.level())
                || !acceleratedDamage$isWeaponTimer(this.useItem, self)) {
            return this.useItemRemaining;
        }
        return this.useItemRemaining > 0
                ? Math.max(1, this.useItemRemaining - VirtualTime.LAST_OFFSET)
                : this.useItemRemaining - VirtualTime.LAST_OFFSET;
    }

    /**
     * A kinetic item is a weapon's timer only when its use is the spear's. Vanilla gives a
     * consumable's use and a blocking item's use precedence over the kinetic one ({@code
     * Item.java:204-220}, {@code :325-330}), so an item that carries both keeps eating, drinking or
     * blocking at vanilla speed.
     */
    @Unique
    private boolean acceleratedDamage$isWeaponTimer(ItemStack stack, LivingEntity user) {
        if (stack.getItem() instanceof TridentItem) {
            return acceleratedDamage$tridentIsWeaponTimer(stack, user);
        }
        return stack.getItem() instanceof ProjectileWeaponItem
                || stack.has(DataComponents.KINETIC_WEAPON)
                        && !stack.has(DataComponents.CONSUMABLE)
                        && !stack.has(DataComponents.BLOCKS_ATTACKS);
    }

    /**
     * Whether a trident's use is a weapon's timer, which it is unless the trident has Riptide.
     * Reading the spin strength allocates ({@code EnchantmentHelper.java:428-431}), so it is read
     * once for a stack and its enchantments, and again only when either changes.
     */
    @Unique
    private boolean acceleratedDamage$tridentIsWeaponTimer(ItemStack stack, LivingEntity user) {
        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (stack != this.acceleratedDamage$decidedStack
                || enchantments != this.acceleratedDamage$decidedEnchantments) {
            this.acceleratedDamage$decidedTimer =
                    EnchantmentHelper.getTridentSpinAttackStrength(stack, user) <= 0.0F;
            this.acceleratedDamage$decidedStack = stack;
            this.acceleratedDamage$decidedEnchantments = enchantments;
        }
        return this.acceleratedDamage$decidedTimer;
    }
}
