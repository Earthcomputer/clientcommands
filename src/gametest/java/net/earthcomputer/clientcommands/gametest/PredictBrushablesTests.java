package net.earthcomputer.clientcommands.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.earthcomputer.clientcommands.command.PredictBrushablesCommand;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;

import static net.earthcomputer.clientcommands.gametest.ClientCommandsClientGameTest.*;

@SuppressWarnings("UnstableApiUsage")
final class PredictBrushablesTests {
    @TestCase(newWorld = true)
    private static void testPredictBrushables(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().adjustSettings(settings -> {
            var preset = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
            settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(preset));
            settings.setSeed("1");
            settings.setGenerateStructures(true);
            settings.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
            settings.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
            settings.getGameRules().set(GameRules.ADVANCE_WEATHER, false, null);
        }).create()) {
            // Naturally generated blocks in world seed 1: pyramid, warm ruin, cold ruin, trial chamber.
            for (BlockPos pos : List.of(new BlockPos(287, 69, 9566), new BlockPos(-579, 50, 782), new BlockPos(-147, 37, -268), new BlockPos(277, -18, 227))) {
                runTest(context, pos.toShortString(), () -> checkPrediction(context, singleplayer, pos));
            }
        }
    }

    private static void checkPrediction(ClientGameTestContext context, TestSingleplayerContext singleplayer, BlockPos pos) {
        singleplayer.getServer().waitFor(_ -> singleplayer.getConnection().getServerPlayer().connection.hasClientLoaded());
        clearInventory(singleplayer);
        give(singleplayer, Items.BRUSH);
        singleplayer.getServer().runOnServer(_ -> {
            ServerLevel level = singleplayer.getConnection().getServerLevel();
            // Expose the top face, keeping the generated block entity and its loot untouched.
            fill(level, pos.above(), pos.above(5), Blocks.AIR.defaultBlockState());
            ServerPlayer player = singleplayer.getConnection().getServerPlayer();
            // Stay out of pickup range; creative breaking drops only the pot's contents.
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            teleport(level, player, Vec3.atBottomCenterOf(pos.above(3)), 0, 90);
        });
        // Flush batched block updates and wait for the teleport acknowledgment.
        context.waitTick();
        singleplayer.getConnection().waitForClientboundPackets();
        singleplayer.getConnection().waitForServerboundPackets();
        // After teleporting, the generic chunk wait may still check the previous view center.
        context.waitFor(_ -> singleplayer.getConnection().getClientLevel().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) != null,
            TestServerConnection.DEFAULT_CHUNK_LOAD_TIMEOUT);
        singleplayer.getConnection().waitForChunksDownload();
        // Chunk loading may enqueue further block and block-entity updates.
        context.waitTick();
        singleplayer.getConnection().waitForClientboundPackets();

        boolean pot = context.computeOnClient(_ -> singleplayer.getConnection().getClientLevel().getBlockState(pos).is(Blocks.DECORATED_POT));
        var prediction = context.computeOnClient(_ ->
            Objects.requireNonNull(PredictBrushablesCommand.predictLootTable(singleplayer.getConnection().getClientLevel(), pos), "No loot-table prediction at " + pos)
        );
        long actualSeed = singleplayer.getServer().computeOnServer(_ -> {
            ServerLevel level = singleplayer.getConnection().getServerLevel();
            return Objects.requireNonNull(level.getBlockEntity(pos)).saveCustomOnly(level.registryAccess()).getLong("LootTableSeed").orElseThrow();
        });
        assertEquals(actualSeed, prediction.seed(), () -> "Wrong loot seed at " + pos + ": expected " + actualSeed + ", got " + prediction.seed());

        List<ItemStack> predicted = context.computeOnClient(_ ->
            PredictBrushablesCommand.predictDrops(singleplayer.getConnection().getClientLevel(), singleplayer.getConnection().getClientPlayer(), prediction)
        );
        int button = pot ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT;
        context.getInput().holdMouse(button);
        try {
            singleplayer.getServer().waitFor(_ -> singleplayer.getConnection().getServerLevel().getBlockEntity(pos) == null, 200);
        } finally {
            context.getInput().releaseMouse(button);
        }
        List<ItemStack> drops = singleplayer.getServer().computeOnServer(_ ->
            singleplayer.getConnection().getServerLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream().map(entity -> entity.getItem().copy()).toList()
        );
        assertTrue(ItemStack.listMatches(predicted, drops), () -> "Wrong loot at " + pos + ": predicted " + predicted + ", got " + drops);
    }
}
