package dev.handsonarcana.mortar;

import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.core.GrindingMotion;
import dev.handsonarcana.recipe.MortarRecipe;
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

public final class MortarLogic implements StationLogic {
    public static final SlotRef BOWL = SlotRef.of("bowl"), PRODUCT = SlotRef.of("product");
    private final GrindingMotion motion = new GrindingMotion();
    private UUID holding;
    private long lastSound = -20;

    private Optional<RecipeHolder<MortarRecipe>> recipe(StationContext ctx, ItemStack stack) {
        if (stack.isEmpty() || !(ctx.level() instanceof ServerLevel level)) return Optional.empty();
        return level.recipeAccess().getRecipeFor(Arcana.GRINDING, new SingleRecipeInput(stack), level);
    }

    @Override public boolean mayPlace(StationContext ctx, Player player, SlotRef slot, ItemStack stack) {
        return BOWL.equals(slot) && ctx.state().getItem(PRODUCT).isEmpty() && recipe(ctx, stack).isPresent();
    }

    @Override public void onSlotChanged(StationContext ctx, SlotRef slot) {
        if (BOWL.equals(slot)) {
            ctx.state().setData(new CompoundTag());
            motion.lift();
        }
    }

    @Override public void onClose(StationContext ctx, Player player) {
        holding = null;
        motion.lift();
    }

    @Override public void onCustomAction(StationContext ctx, Player player, String action, CompoundTag data) {
        if (!ctx.users().contains(player) || !player.isAlive() || player.isSpectator()
                || !ctx.blockState().is(Arcana.BLOCK) || !(ctx.blockEntity() instanceof MortarEntity)
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(ctx.pos())) > 25) return;

        if (action.equals("grab") || action.equals("release")) {
            holding = action.equals("grab") ? player.getUUID() : null;
            motion.lift();
            return;
        }
        if (!action.equals("move") || !player.getUUID().equals(holding)) return;
        long tick = ctx.level().getGameTime();
        float work = motion.sample(tick, data.getFloatOr("x", Float.NaN), data.getFloatOr("z", Float.NaN));
        if (work <= 0 || !ctx.state().getItem(PRODUCT).isEmpty()) return;
        ItemStack input = ctx.state().getItem(BOWL);
        recipe(ctx, input).ifPresent(holder -> grind(ctx, input, holder, work, tick));
    }

    private void grind(StationContext ctx, ItemStack input, RecipeHolder<MortarRecipe> holder, float distance, long tick) {
        MortarRecipe recipe = holder.value();
        String key = holder.id().identifier().toString();
        CompoundTag batch = ctx.state().data();
        float previous = key.equals(batch.getStringOr("recipe", "")) ? batch.getFloatOr("travel", 0) : 0;
        var level = (ServerLevel) ctx.level();
        float travel = previous + distance * level.getGameRules().get(Arcana.GRINDING_SENSITIVITY) / 100f;
        if (travel >= recipe.totalTravel()) {
            ItemStack result = recipe.assemble(new SingleRecipeInput(input));
            ctx.state().setItem(BOWL, ItemStack.EMPTY);
            ctx.state().setItem(PRODUCT, result);
            ctx.state().setData(new CompoundTag());
            motion.lift();
            ctx.level().playSound(null, ctx.pos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.55f, 1.2f);
        } else {
            batch.putString("recipe", key);
            batch.putFloat("travel", travel);
            batch.putFloat("fraction", travel / recipe.totalTravel());
            batch.putInt("color", recipe.color());
            ctx.state().setData(batch);
            if (tick - lastSound >= 7) {
                ctx.level().playSound(null, ctx.pos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25f, 1.25f);
                lastSound = tick;
            }
        }
        ctx.blockEntity().setChanged();
    }
}
