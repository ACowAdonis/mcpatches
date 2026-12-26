package net.aunaturel.mcpatches;

import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * MineColonies Patches: a collection of fixes for MineColonies in the Au Naturel modpack.
 *
 * <p>First fix: makes MineColonies ignore NBT-tagging companion mods (Salt, Spoiled) when matching
 * food, implemented in {@link net.aunaturel.mcpatches.mixin.ItemStackUtilsMixin}. This entrypoint
 * only wires up an optional config for additional NBT keys to ignore.
 */
@Mod(MineColoniesPatches.MODID)
public class MineColoniesPatches
{
    public static final String MODID = "mcpatches";
    private static final Logger LOGGER = LoggerFactory.getLogger("MineColoniesPatches");

    /** Default substitute for {@code minecraft:enchanting_table}: the pack's Research Table. */
    public static final String DEFAULT_SUBSTITUTE_ID = "extendedcrafting:advanced_table";

    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA_KEYS;
    private static final ForgeConfigSpec.ConfigValue<String> SUBSTITUTE_ID;

    static
    {
        final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment(
            "Additional NBT keys that MineColonies should ignore when comparing item stacks.",
            "The keys 'Salted', 'spoiled:SpoilTimer' and 'spoiled:SpoilMaxTime' are always ignored.",
            "Add other mods' top-level food NBT keys here if they break dining-hall / request matching.");
        EXTRA_KEYS = builder.defineListAllowEmpty(
            List.of("extraIgnoredNbtKeys"),
            () -> new ArrayList<String>(),
            o -> o instanceof String && !((String) o).isBlank());
        SUBSTITUTE_ID = builder
            .comment(
                "Registry id of the block substituted for minecraft:enchanting_table in MineColonies builds.",
                "Default is the Au Naturel pack's Research Table. If the block is not installed, no substitution occurs.")
            .define("enchantingTableSubstitute", DEFAULT_SUBSTITUTE_ID);
        SPEC = builder.build();
    }

    public MineColoniesPatches()
    {
        final FMLJavaModLoadingContext context = FMLJavaModLoadingContext.get();
        context.getModEventBus().addListener(this::onConfig);
        context.getModEventBus().addListener(this::onLoadComplete);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC);
        LOGGER.info("MineColonies Patches loaded; default ignored NBT keys: {}", IgnoredNbtKeys.DEFAULTS);
    }

    /**
     * Registers the enchanting-table -> Research Table placement substitution into Structurize's
     * global handler list. Done at load-complete: MineColonies registers its own handlers in its
     * {@code onLoadComplete}, and {@link PlacementHandlers#add(Object)} inserts at index 3 (ahead of
     * Structurize's ContainerPlacementHandler and the general fallback) while clearing the handler
     * cache, so the result is correct regardless of inter-mod listener order. Registries are frozen
     * by now, so the substitute resolves in the handler's constructor.
     */
    private void onLoadComplete(final FMLLoadCompleteEvent event)
    {
        String id;
        try
        {
            id = SUBSTITUTE_ID.get();
        }
        catch (final IllegalStateException notLoaded)
        {
            id = DEFAULT_SUBSTITUTE_ID;
        }
        final ResearchTablePlacementHandler handler = new ResearchTablePlacementHandler(id);
        PlacementHandlers.add(handler);
        LOGGER.info("Registered enchanting-table -> '{}' build substitution (active={}).", id, handler.isActive());
    }

    private void onConfig(final ModConfigEvent event)
    {
        if (event.getConfig().getSpec() != SPEC)
        {
            return;
        }
        final List<String> extra = new ArrayList<>();
        for (final String key : EXTRA_KEYS.get())
        {
            extra.add(key);
        }
        IgnoredNbtKeys.configure(extra);
        LOGGER.info("Ignored NBT keys for MineColonies item matching: {}", IgnoredNbtKeys.active());
    }
}
