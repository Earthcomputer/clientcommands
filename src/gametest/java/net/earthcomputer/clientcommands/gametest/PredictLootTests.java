package net.earthcomputer.clientcommands.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.earthcomputer.clientcommands.command.PredictLootCommand;
import net.earthcomputer.clientcommands.gametest.mixin.BrushableBlockEntityAccessor;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

import static net.earthcomputer.clientcommands.gametest.ClientCommandsClientGameTest.*;

@SuppressWarnings("UnstableApiUsage")
final class PredictLootTests {
    private enum Kind {
        DESERT_PYRAMID(Blocks.SUSPICIOUS_SAND, BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY),
        WARM_OCEAN_RUIN(Blocks.SUSPICIOUS_SAND, BuiltInLootTables.OCEAN_RUIN_WARM_ARCHAEOLOGY),
        COLD_OCEAN_RUIN(Blocks.SUSPICIOUS_GRAVEL, BuiltInLootTables.OCEAN_RUIN_COLD_ARCHAEOLOGY),
        TRIAL_CHAMBER(Blocks.DECORATED_POT, BuiltInLootTables.TRIAL_CHAMBERS_CORRIDOR_POT),
        ;

        final Block block;
        final ResourceKey<LootTable> lootTable;

        Kind(Block block, ResourceKey<LootTable> lootTable) {
            this.block = block;
            this.lootTable = lootTable;
        }
    }

    private record Case(Kind kind, BlockPos pos) {
        @Override
        public String toString() {
            return kind + " " + pos.toShortString();
        }
    }

    // Naturally generated blocks in world seed 1, each in a different structure. Except for trial chambers, each block is
    // in its structure's start chunk, found by generating features in that chunk first.
    private static final List<Case> CASES = List.of(
        new Case(Kind.DESERT_PYRAMID, new BlockPos(287, 69, 9566)),
        new Case(Kind.DESERT_PYRAMID, new BlockPos(-10985, 56, -3362)),
        new Case(Kind.DESERT_PYRAMID, new BlockPos(14542, 64, -2553)),
        new Case(Kind.WARM_OCEAN_RUIN, new BlockPos(-275, 49, 768)),
        new Case(Kind.WARM_OCEAN_RUIN, new BlockPos(96, 51, 2257)),
        new Case(Kind.WARM_OCEAN_RUIN, new BlockPos(-1741, 50, 1729)),
        new Case(Kind.COLD_OCEAN_RUIN, new BlockPos(144, 48, -462)),
        new Case(Kind.COLD_OCEAN_RUIN, new BlockPos(2288, 53, 775)),
        new Case(Kind.COLD_OCEAN_RUIN, new BlockPos(160, 48, 2944)),
        new Case(Kind.TRIAL_CHAMBER, new BlockPos(277, -18, 227)),
        new Case(Kind.TRIAL_CHAMBER, new BlockPos(204, -17, -324)),
        new Case(Kind.TRIAL_CHAMBER, new BlockPos(-920, -23, 571))
    );

    private static final int CLIENT_READY_TIMEOUT = 200;
    private static final int BREAK_TIMEOUT = 300;

    @TestCase(newWorld = true)
    private static void testPredictLoot(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().adjustSettings(settings -> {
            var preset = settings.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL);
            settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(preset));
            settings.setSeed("1");
            settings.setGenerateStructures(true);
            // Stop mobs such as drowned from spawning and interfering with the blocks or drops.
            settings.setDifficulty(Difficulty.PEACEFUL);
            settings.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
            settings.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
            settings.getGameRules().set(GameRules.ADVANCE_WEATHER, false, null);
        }).create()) {
            for (Case testCase : CASES) {
                runTest(context, testCase.toString(), () -> checkPrediction(context, singleplayer, testCase));
            }
        }
    }

    private static void checkPrediction(ClientGameTestContext context, TestSingleplayerContext singleplayer, Case testCase) {
        Kind kind = testCase.kind();
        BlockPos pos = testCase.pos();

        singleplayer.getServer().waitFor(_ -> singleplayer.getConnection().getServerPlayer().connection.hasClientLoaded());
        clearInventory(singleplayer);
        give(singleplayer, Items.BRUSH);

        // Check the generated block on the server before touching anything.
        long actualSeed = singleplayer.getServer().computeOnServer(_ -> {
            ServerLevel level = singleplayer.getConnection().getServerLevel();
            // Generating a chunk fully also runs features in its neighbors concurrently, and whichever chunk places a
            // structure piece first fixes its height. Generate features in this chunk alone first to make that deterministic.
            level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FEATURES, true);
            Block actualBlock = level.getBlockState(pos).getBlock();
            assertEquals(kind.block, actualBlock, () -> "Expected " + kind.block + " at " + pos + " on the server, got " + actualBlock);
            BlockEntity blockEntity = Objects.requireNonNull(level.getBlockEntity(pos), () -> "No block entity at " + pos + " on the server");
            ResourceKey<LootTable> actualLootTable;
            long lootTableSeed;
            if (blockEntity instanceof RandomizableContainer container) {
                actualLootTable = container.getLootTable();
                lootTableSeed = container.getLootTableSeed();
            } else if (blockEntity instanceof BrushableBlockEntity) {
                BrushableBlockEntityAccessor accessor = (BrushableBlockEntityAccessor) blockEntity;
                actualLootTable = accessor.getLootTable();
                lootTableSeed = accessor.getLootTableSeed();
            } else {
                throw new AssertionError("Unexpected block entity " + blockEntity + " at " + pos);
            }
            assertEquals(kind.lootTable, actualLootTable, () -> "Expected loot table " + kind.lootTable.identifier() + " at " + pos + ", got " + actualLootTable);
            return lootTableSeed;
        });

        singleplayer.getServer().runOnServer(_ -> {
            ServerLevel level = singleplayer.getConnection().getServerLevel();
            // Expose the top face, keeping the generated block entity and its loot untouched.
            fill(level, pos.above(), pos.above(5), Blocks.AIR.defaultBlockState());
            // Cap the column so sand above it can't fall onto the target.
            fill(level, pos.above(6), pos.above(6), Blocks.BARRIER.defaultBlockState());
            ServerPlayer player = singleplayer.getConnection().getServerPlayer();
            // Stay out of pickup range; creative breaking drops only the pot's contents.
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            teleport(level, player, Vec3.atBottomCenterOf(pos.above(3)), 0, 90);
        });

        // Wait until the client has the expected block (and block entity, for pots) and is aiming at it.
        try {
            context.waitFor(client -> {
                var level = Objects.requireNonNull(client.level);
                if (!level.getBlockState(pos).is(kind.block)) {
                    return false;
                }
                return client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
            }, CLIENT_READY_TIMEOUT);
        } catch (AssertionError e) {
            String state = context.computeOnClient(client -> {
                var level = Objects.requireNonNull(client.level);
                String target = client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().toShortString() + " " + level.getBlockState(hit.getBlockPos()) : String.valueOf(client.hitResult == null ? null : client.hitResult.getType());
                return "client block " + level.getBlockState(pos) + ", block entity " + level.getBlockEntity(pos) + ", player at " + Objects.requireNonNull(client.player).position() + ", targeting " + target;
            });
            throw new AssertionError("Timed out waiting for the client to target " + kind.block + " at " + pos + ": " + state, e);
        }

        // A chunk's entities load asynchronously, separately from its blocks, and drops added before then stay invisible until
        // they load. Pots break instantly, so wait for the chunk's entities to load and tick.
        ChunkPos chunkPos = ChunkPos.containing(pos);
        singleplayer.getServer().waitFor(_ -> singleplayer.getConnection().getServerLevel().areEntitiesActuallyLoadedAndTicking(chunkPos), CLIENT_READY_TIMEOUT);

        var prediction = context.computeOnClient(_ ->
            Objects.requireNonNull(PredictLootCommand.predictLootTable(singleplayer.getConnection().getClientLevel(), pos), "No loot-table prediction at " + pos)
        );
        assertEquals(actualSeed, prediction.seed(), () -> "Wrong loot seed at " + pos + ": expected " + actualSeed + ", got " + prediction.seed());

        List<ItemStack> predicted = context.computeOnClient(_ ->
            PredictLootCommand.predictDrops(singleplayer.getConnection().getClientLevel(), singleplayer.getConnection().getClientPlayer(), prediction)
        );
        int button = kind.block == Blocks.DECORATED_POT ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT;
        String beforeBreak = singleplayer.getServer().computeOnServer(_ -> describeSurroundings(singleplayer, pos));
        // Snapshot the surroundings in the same tick the block disappears, to diagnose missing drops.
        AtomicReference<String> atBreak = new AtomicReference<>();
        context.getInput().holdMouse(button);
        try {
            singleplayer.getServer().waitFor(_ -> {
                if (singleplayer.getConnection().getServerLevel().getBlockState(pos).is(kind.block)) {
                    return false;
                }
                atBreak.set(describeSurroundings(singleplayer, pos));
                return true;
            }, BREAK_TIMEOUT);
        } finally {
            context.getInput().releaseMouse(button);
        }
        // Dropped items float up in water and may be picked up by the player, so count both.
        List<ItemStack> drops = singleplayer.getServer().computeOnServer(_ -> {
            List<ItemStack> items = new ArrayList<>();
            singleplayer.getConnection().getServerLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(entity -> items.add(entity.getItem().copy()));
            for (ItemStack stack : singleplayer.getConnection().getServerPlayer().getInventory()) {
                if (!stack.isEmpty() && !stack.is(Items.BRUSH)) {
                    items.add(stack.copy());
                }
            }
            return items;
        });
        if (!ItemStack.listMatches(predicted, drops)) {
            String afterBreak = singleplayer.getServer().computeOnServer(_ -> describeSurroundings(singleplayer, pos));
            throw new AssertionError("Wrong loot at " + pos + ": predicted " + predicted + ", got " + drops
                + "\n  before break: " + beforeBreak
                + "\n  at break: " + atBreak.get()
                + "\n  after break: " + afterBreak);
        }
    }

    private static String describeSurroundings(TestSingleplayerContext singleplayer, BlockPos pos) {
        ServerLevel level = singleplayer.getConnection().getServerLevel();
        ServerPlayer player = singleplayer.getConnection().getServerPlayer();
        List<String> inventory = new ArrayList<>();
        for (ItemStack stack : player.getInventory()) {
            if (!stack.isEmpty()) {
                inventory.add(stack.toString());
            }
        }
        List<String> entities = level.getEntities((Entity) null, new AABB(pos).inflate(16), entity -> entity != player).stream()
            .map(entity -> entity instanceof ItemEntity item
                ? "item " + item.getItem() + " at " + item.position() + " age " + item.getAge()
                : EntityType.getKey(entity.getType()) + " at " + entity.position())
            .toList();
        return "gameTime=" + level.getGameTime()
            + ", block=" + level.getBlockState(pos)
            + ", blockEntity=" + level.getBlockEntity(pos)
            + ", player at " + player.position() + " (" + player.gameMode() + ")"
            + ", inventory=" + inventory
            + ", entities within 16=" + entities;
    }
}
