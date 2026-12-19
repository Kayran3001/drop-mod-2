package fr.dropmod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class DropMod implements ModInitializer {

    /** Nombre maximum d'objets (stacks) au sol créés par une seule commande, pour éviter de faire planter le serveur. */
    private static final int MAX_ENTITIES = 2000;

    /** Nombre maximum d'objets au total par commande. */
    private static final int MAX_TOTAL = 1_000_000;

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(
                Commands.literal("drop")
                    .then(Commands.argument("item", ItemArgument.item(registryAccess))
                        .executes(ctx -> drop(ctx.getSource(), ItemArgument.getItem(ctx, "item"), 1))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX_TOTAL))
                            .executes(ctx -> drop(
                                ctx.getSource(),
                                ItemArgument.getItem(ctx, "item"),
                                IntegerArgumentType.getInteger(ctx, "amount")
                            ))
                        )
                    )
            )
        );
    }

    private static int drop(CommandSourceStack source, ItemInput input, int amount) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();

        int maxStack = input.createItemStack(1, false).getMaxStackSize();
        int stacks = (amount + maxStack - 1) / maxStack;

        if (stacks > MAX_ENTITIES) {
            source.sendFailure(Component.literal(
                "Trop d'objets : cela créerait " + stacks + " piles au sol (maximum " + MAX_ENTITIES + ")."
            ));
            return 0;
        }

        Vec3 look = player.getLookAngle();
        double x = player.getX() + look.x * 0.5;
        double y = player.getEyeY() - 0.3;
        double z = player.getZ() + look.z * 0.5;

        int remaining = amount;
        while (remaining > 0) {
            int count = Math.min(remaining, maxStack);
            remaining -= count;

            ItemStack stack = input.createItemStack(count, false);
            ItemEntity entity = new ItemEntity(level, x, y, z, stack);
            entity.setPickUpDelay(20);
            entity.setDeltaMovement(
                look.x * 0.2 + (level.random.nextDouble() - 0.5) * 0.2,
                0.2 + level.random.nextDouble() * 0.1,
                look.z * 0.2 + (level.random.nextDouble() - 0.5) * 0.2
            );
            level.addFreshEntity(entity);
        }

        ItemStack sample = input.createItemStack(1, false);
        source.sendSuccess(() -> Component.literal("Drop de " + amount + "x ")
            .append(sample.getHoverName()), false);
        return amount;
    }
}
