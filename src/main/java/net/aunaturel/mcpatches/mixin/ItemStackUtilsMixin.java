package net.aunaturel.mcpatches.mixin;

import com.minecolonies.api.util.ItemStackUtils;
import net.aunaturel.mcpatches.IgnoredNbtKeys;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Neutralises companion-mod NBT (Salt, Spoiled, ...) at MineColonies' single item-comparison
 * chokepoint.
 *
 * <p>All overloads of {@code compareItemStacksIgnoreStackSize} funnel into the six-argument
 * variant, and {@code ItemStorage.equals} (used by the restaurant menu {@code HashSet},
 * requests, warehouse stocking, ...) routes through it. We replace the two incoming
 * {@link ItemStack} arguments with copies that have the ignored keys removed, so the vanilla
 * comparison logic runs unchanged on normalised stacks.
 *
 * <p>{@code remap = false}: the target is a MineColonies method (its name is never obfuscated),
 * and {@code net/minecraft/world/item/ItemStack} class names are not obfuscated in 1.20.1, so
 * the descriptor is valid as written and no refmap entry is required.
 */
@Mixin(value = ItemStackUtils.class, remap = false)
public abstract class ItemStackUtilsMixin
{
    private static final String TARGET =
        "compareItemStacksIgnoreStackSize(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;ZZZZ)Z";

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, index = 0, remap = false)
    private static ItemStack mcpatches$stripFirst(final ItemStack stack)
    {
        return IgnoredNbtKeys.stripIgnored(stack);
    }

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, index = 1, remap = false)
    private static ItemStack mcpatches$stripSecond(final ItemStack stack)
    {
        return IgnoredNbtKeys.stripIgnored(stack);
    }
}
