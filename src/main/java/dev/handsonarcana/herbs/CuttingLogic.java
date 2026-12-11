package dev.handsonarcana.herbs;

import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import java.util.UUID;

final class CuttingLogic implements StationLogic {
    private UUID holding;
    private PlantCuttingRecipe strokeRecipe;
    private int startSide;
    private boolean passedInside;
    private long lastTick = -1;
    private float lastX;

    private Optional<PlantCuttingRecipe> recipe(StationContext ctx, ItemStack stack) {
        if (stack.isEmpty() || !(ctx.level() instanceof ServerLevel level)) return Optional.empty();
        return level.recipeAccess().getRecipeFor(PlantCuttingRecipe.TYPE, new SingleRecipeInput(stack), level)
                .map(RecipeHolder::value);
    }

    @Override public boolean mayPlace(StationContext ctx, Player player, SlotRef slot, ItemStack stack) {
        return HerbBoard.PLANT.equals(slot) && ctx.state().getItem(HerbBoard.PLANT).isEmpty()
                && ctx.state().getItem(HerbBoard.CUTTINGS).isEmpty() && recipe(ctx, stack).isPresent();
    }

    @Override public void onSlotChanged(StationContext ctx, SlotRef slot) { resetStroke(); }

    @Override public void onClose(StationContext ctx, Player player) {
        holding = null;
        resetStroke();
    }

    @Override public void onCustomAction(StationContext ctx, Player player, String action, CompoundTag data) {
        if (!ctx.users().contains(player) || !player.isAlive() || player.isSpectator()
                || !(ctx.blockEntity() instanceof HerbBoardEntity) || !ctx.blockState().is(HerbBoard.BLOCK)
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(ctx.pos())) > 25) return;
        if (action.equals("shears_release") || !player.containerMenu.getCarried().isEmpty()) {
            holding = null;
            resetStroke();
        } else if (action.equals("shears_grab")) {
            holding = player.getUUID();
            resetStroke();
        } else if (action.equals("shears_move") && player.getUUID().equals(holding)
                && ctx.state().getItem(HerbBoard.CUTTINGS).isEmpty()) {
            ItemStack plant = ctx.state().getItem(HerbBoard.PLANT);
            recipe(ctx, plant).ifPresent(r -> {
                if (crossed(r, ctx.level().getGameTime(), data.getFloatOr("x", Float.NaN), data.getFloatOr("z", Float.NaN))) {
                    var result = r.assemble(new SingleRecipeInput(plant));
                    ctx.state().setItem(HerbBoard.PLANT, ItemStack.EMPTY);
                    ctx.state().setItem(HerbBoard.CUTTINGS, result);
                    ctx.blockEntity().setChanged();
                    ctx.level().playSound(null, ctx.pos(), SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.65f, 1.15f);
                    resetStroke();
                }
            });
        }
    }

    private void resetStroke() {
        startSide = 0;
        passedInside = false;
        lastTick = -1;
        strokeRecipe = null;
    }

    private boolean crossed(PlantCuttingRecipe recipe, long tick, float x, float z) {
        if (lastTick == tick) return false;
        var cut = recipe.cut();
        if (!Float.isFinite(x) || !Float.isFinite(z) || Math.abs(z - cut.z()) > 1
                || x < cut.left() - 2 || x > cut.right() + 2) {
            resetStroke();
            return false;
        }
        if (strokeRecipe != recipe || tick - lastTick > 5 || Math.abs(x - lastX) > 3) resetStroke();
        strokeRecipe = recipe;
        lastTick = tick;
        lastX = x;
        int side = x <= cut.left() ? -1 : x >= cut.right() ? 1 : 0;
        if (startSide == 0) startSide = side;
        else if (side == 0) passedInside = true;
        else if (side != startSide) {
            if (passedInside) return true;
            startSide = side;
        } else passedInside = false;
        return false;
    }
}
