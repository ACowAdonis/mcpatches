package net.aunaturel.mcpatches;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Holds the set of NBT keys that MineColonies should ignore when comparing item stacks,
 * and the routine that strips them prior to comparison.
 *
 * <p>Background: {@code ItemStackUtils.compareItemStacksIgnoreStackSize} falls back to exact
 * NBT equality for any item not registered in MineColonies' {@code CHECKED_NBT_KEYS} datapack.
 * Companion food mods add their own NBT to otherwise-vanilla food:
 * <ul>
 *   <li>Salt   -> {@code Salted} (boolean)</li>
 *   <li>Spoiled -> {@code spoiled:SpoilTimer}, {@code spoiled:SpoilMaxTime} (ints; the timer
 *       increments every tick)</li>
 * </ul>
 * The extra/ever-changing NBT makes such food fail to match the restaurant menu, so waiters
 * refuse to serve it. Stripping these keys before comparison restores matching everywhere
 * MineColonies compares stacks (menu, requests, warehouse), without affecting any other NBT.
 */
public final class IgnoredNbtKeys
{
    /** Keys always ignored, independent of config. */
    public static final Set<String> DEFAULTS = Set.of(
        "Salted",                 // io.github.mortuusars.salt.Salting#SALTED_KEY
        "spoiled:SpoilTimer",     // com.mrbysco.spoiled.Constants#SPOIL_TAG
        "spoiled:SpoilMaxTime"    // com.mrbysco.spoiled.Constants#SPOIL_TIME_TAG
    );

    /**
     * Live set of ignored keys (defaults plus any configured extras). Replaced wholesale on
     * config (re)load; {@code volatile} so the comparison thread always sees a consistent set.
     */
    private static volatile Set<String> ignoredKeys = new LinkedHashSet<>(DEFAULTS);

    private IgnoredNbtKeys() {}

    /** Rebuild the active set as the defaults plus the supplied extra keys. */
    public static void configure(final Collection<String> extraKeys)
    {
        final Set<String> merged = new LinkedHashSet<>(DEFAULTS);
        merged.addAll(extraKeys);
        ignoredKeys = merged;
    }

    public static Set<String> active()
    {
        return ignoredKeys;
    }

    /**
     * Returns a stack equivalent to {@code stack} for comparison purposes, with all ignored
     * keys removed. Returns the original stack untouched when nothing needs stripping (the
     * overwhelmingly common case), so the hot path allocates nothing. Never mutates the input.
     *
     * <p>If removing the keys empties the tag, the tag is dropped entirely so the result compares
     * equal to a stack that never had a tag (e.g. a clean menu entry).
     */
    public static ItemStack stripIgnored(final ItemStack stack)
    {
        if (stack == null || stack.isEmpty() || !stack.hasTag())
        {
            return stack;
        }

        final CompoundTag tag = stack.getTag();
        final Set<String> keys = ignoredKeys;

        boolean present = false;
        for (final String key : keys)
        {
            if (tag.contains(key))
            {
                present = true;
                break;
            }
        }
        if (!present)
        {
            return stack;
        }

        final ItemStack copy = stack.copy();
        final CompoundTag copyTag = copy.getTag();
        for (final String key : keys)
        {
            copyTag.remove(key);
        }
        if (copyTag.isEmpty())
        {
            copy.setTag(null);
        }
        return copy;
    }

    /** Parse a comma/whitespace separated string into individual keys (for config convenience). */
    public static Set<String> parse(final String csv)
    {
        final Set<String> out = new LinkedHashSet<>();
        for (final String part : csv.split("[,\\s]+"))
        {
            final String trimmed = part.trim();
            if (!trimmed.isEmpty())
            {
                out.add(trimmed);
            }
        }
        return out;
    }
}
