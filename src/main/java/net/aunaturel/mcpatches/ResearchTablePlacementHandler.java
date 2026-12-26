package net.aunaturel.mcpatches;

import com.ldtteam.structurize.placement.IPlacementContext;
import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Tuple;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Structurize placement handler that substitutes a configurable block (the Au Naturel pack's
 * "Research Table", {@code extendedcrafting:advanced_table}) for any blueprint occurrence of
 * {@link Blocks#ENCHANTING_TABLE}.
 *
 * <p>The pack removes the enchanting-table item, so the ~187 MineColonies / style-pack builds that
 * place {@code minecraft:enchanting_table} would otherwise be gated on an unobtainable material.
 * Structurize routes every build's bill-of-materials, placement and "already built" check through
 * the single global {@code PlacementHandlers.handlers} list, dispatched per <em>blueprint</em>
 * block via {@code PlacementHandlers.getHandler}. Keying this handler on the enchanting-table block
 * therefore fixes all three for MineColonies and every style pack at once, and survives blueprint
 * updates because it targets the block, not the blueprint files.
 *
 * <p>Dispatch order: registered via {@code PlacementHandlers.add(this)}, which inserts at index 3 -
 * ahead of Structurize's {@code ContainerPlacementHandler} (index ~19, which would otherwise claim
 * the enchanting table because it is a {@code BaseEntityBlock}) and the general fallback (index
 * ~20) - and clears the handler cache. {@code getHandler} returns the first handler whose
 * {@link #canHandle} is true, so this handler wins for the enchanting table only.
 *
 * <p>No hard ExtendedCrafting compile dependency: the substitute is resolved once from the block
 * registry by id. If absent (mod not installed) the handler is inert ({@link #canHandle} false) and
 * the default handlers run unchanged - no crash.
 */
public class ResearchTablePlacementHandler implements IPlacementHandler
{
    private static final Logger LOGGER = LoggerFactory.getLogger("MineColoniesPatches");

    /** Flags for {@link Level#setBlock}: {@code UPDATE_ALL == 3}, matching Structurize's handlers. */
    private static final int PLACE_FLAGS = Block.UPDATE_ALL;

    /** The resolved substitute block, or {@code null} if its id is not registered. */
    private final Block substituteBlock;

    /** The item form of {@link #substituteBlock} (what the build requires), or {@code null}. */
    private final Item substituteItem;

    /**
     * @param substituteId registry id of the block to place instead of the enchanting table
     *                     (e.g. {@code extendedcrafting:advanced_table}). Resolved immediately;
     *                     registries are frozen by the time this handler is constructed
     *                     (mod load complete), so a single lookup suffices.
     */
    public ResearchTablePlacementHandler(final String substituteId)
    {
        Block block = null;
        Item item = null;
        final ResourceLocation id = ResourceLocation.tryParse(substituteId);
        if (id == null)
        {
            LOGGER.warn("Invalid enchanting-table substitute id '{}'; substitution disabled.", substituteId);
        }
        else if (!ForgeRegistries.BLOCKS.containsKey(id))
        {
            LOGGER.warn("Enchanting-table substitute '{}' is not registered (mod not installed?); "
                + "substitution disabled, default placement runs.", id);
        }
        else
        {
            block = ForgeRegistries.BLOCKS.getValue(id);
            item = block == null ? null : block.asItem();
            if (item == null || item == Items.AIR)
            {
                item = ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : null;
            }
            if (block == null || item == null || item == Items.AIR)
            {
                LOGGER.warn("Enchanting-table substitute '{}' resolved no usable block/item; "
                    + "substitution disabled.", id);
                block = null;
                item = null;
            }
            else
            {
                LOGGER.info("Enchanting-table builds will require and place '{}' instead.", id);
            }
        }
        this.substituteBlock = block;
        this.substituteItem = item;
    }

    /** @return true once a usable substitute is resolved (otherwise the handler is inert). */
    public boolean isActive()
    {
        return substituteBlock != null && substituteItem != null;
    }

    @Override
    public boolean canHandle(final Level world, final BlockPos pos, final BlockState blockState)
    {
        return isActive() && blockState.getBlock() == Blocks.ENCHANTING_TABLE;
    }

    @Override
    public List<ItemStack> getRequiredItems(
        final Level world,
        final BlockPos pos,
        final BlockState blockState,
        final CompoundTag tileEntityData,
        final IPlacementContext context)
    {
        // Bill-of-materials for this position: one Research Table, never an enchanting table.
        // Mutable list to match the other handlers (callers may filter it).
        final List<ItemStack> items = new ArrayList<>(1);
        if (substituteItem != null)
        {
            items.add(new ItemStack(substituteItem));
        }
        return items;
    }

    @Override
    public ActionProcessingResult handle(
        final Level world,
        final BlockPos pos,
        final BlockState blockState,
        final CompoundTag tileEntityData,
        final IPlacementContext context)
    {
        if (substituteBlock == null)
        {
            return ActionProcessingResult.PASS;
        }
        // Place the substitute's default state. The incoming tileEntityData is the enchanting
        // table's tile data and is intentionally ignored - the substitute (a BaseEntityBlock)
        // creates its own fresh, empty block entity on placement.
        final BlockState placementState = substituteBlock.defaultBlockState();
        if (world.getBlockState(pos).equals(placementState))
        {
            return ActionProcessingResult.PASS;
        }
        if (!world.setBlock(pos, placementState, PLACE_FLAGS))
        {
            return ActionProcessingResult.DENY;
        }
        return ActionProcessingResult.SUCCESS;
    }

    /**
     * Marks the position "built" so the builder skips it (no churn on repeat builds, upgrades or
     * repairs). This handler is only dispatched when the <em>blueprint</em> block is the enchanting
     * table, so a correctly-built position holds the substitute in the world. Checking both states
     * makes the result independent of the Structurize-version world/blueprint argument order; the
     * blueprint block is the enchanting table here and is never the substitute, so testing it is
     * harmless.
     */
    @Override
    public boolean doesWorldStateMatchBlueprintState(
        final BlockState worldState,
        final BlockState blueprintState,
        final Tuple<BlockEntity, CompoundTag> tuple,
        final IPlacementContext context)
    {
        if (substituteBlock != null
            && (worldState.getBlock() == substituteBlock || blueprintState.getBlock() == substituteBlock))
        {
            return true;
        }
        return worldState.equals(blueprintState);
    }

    // handleRemoval is intentionally NOT overridden: the inherited default drops and removes
    // whatever block actually occupies the position (the substitute), which is correct for
    // deconstruction. Verified against Structurize 1.20.1-1.0.816.
}
