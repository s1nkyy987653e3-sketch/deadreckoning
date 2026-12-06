package com.deadreckoning.lobby;

import com.deadreckoning.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Builds the atmospheric Dark Deepslate Start Lobby Chamber inside the Abyssal Canyon dimension:
 * wet reflective tiled floor with subtle crimson glow flecks, hanging chains, flickering redstone
 * torches, flanking RULES / INFO plaques, Dispatcher & Diver role pedestals, and the monumental
 * central glowing red START / WALL SPEED / SETTINGS monolith (zero commands needed!).
 */
public final class LobbyBuilder {
    public static final int MIN_X = -244;
    public static final int MAX_X = -214;
    public static final int FLOOR_Y = 70;
    public static final int CEIL_Y = 85;
    public static final int MIN_Z = -12;
    public static final int MAX_Z = 12;

    public static final BlockPos SPAWN_POS = new BlockPos(-235, FLOOR_Y + 1, 0);
    public static final float SPAWN_YAW = -90.0F; // Facing East (+X) straight at the START altar!

    private LobbyBuilder() {
    }

    public static boolean isInsideLobby(BlockPos pos) {
        return pos.getX() >= MIN_X - 2 && pos.getX() <= MAX_X + 2
                && pos.getY() >= FLOOR_Y - 2 && pos.getY() <= CEIL_Y + 2
                && pos.getZ() >= MIN_Z - 2 && pos.getZ() <= MAX_Z + 2;
    }

    public static void buildLobby(ServerLevel level) {
        BlockState slate = ModBlocks.ABYSS_SLATE.get().defaultBlockState();
        BlockState tile = ModBlocks.WET_LOBBY_TILE.get().defaultBlockState();
        BlockState bricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState cobble = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        BlockState wall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState redLamp = Blocks.REDSTONE_BLOCK.defaultBlockState();
        BlockState redGlass = Blocks.RED_STAINED_GLASS.defaultBlockState();
        BlockState ember = ModBlocks.EMBER_SLATE.get().defaultBlockState();
        BlockState candle = Blocks.RED_CANDLE.defaultBlockState()
                .setValue(CandleBlock.CANDLES, 3)
                .setValue(CandleBlock.LIT, true);
        BlockState candleWhite = Blocks.CANDLE.defaultBlockState()
                .setValue(CandleBlock.CANDLES, 2)
                .setValue(CandleBlock.LIT, true);
        BlockState soulLantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState warmLantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

        // Ensure chunks are loaded first
        for (int cx = (MIN_X - 2) >> 4; cx <= (MAX_X + 2) >> 4; cx++) {
            for (int cz = (MIN_Z - 2) >> 4; cz <= (MAX_Z + 2) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }

        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

        // 1. Shell & hollow cathedral interior
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                boolean borderX = (x == MIN_X || x == MAX_X);
                boolean borderZ = (z == MIN_Z || z == MAX_Z);

                for (int y = FLOOR_Y - 1; y <= CEIL_Y; y++) {
                    p.set(x, y, z);
                    if (y == FLOOR_Y - 1) {
                        boolean redGlowSpot = ((x * 7 + z * 13) & 15) == 0 && x > MIN_X + 2 && x < MAX_X - 2;
                        level.setBlock(p, redGlowSpot ? redLamp : slate, Block.UPDATE_CLIENTS);
                    } else if (y == FLOOR_Y) {
                        boolean puddleGlow = ((x * 7 + z * 13) & 31) == 0 && Math.abs(z) <= 8 && x >= -239 && x <= -225;
                        level.setBlock(p, puddleGlow ? redGlass : (((x + z) & 3) == 0 ? bricks : tile), Block.UPDATE_CLIENTS);
                    } else if (y == CEIL_Y) {
                        level.setBlock(p, slate, Block.UPDATE_CLIENTS);
                    } else if (borderX || borderZ) {
                        boolean ribbed = ((x % 4 == 0 && borderZ) || (z % 4 == 0 && borderX));
                        BlockState ws = ribbed ? cobble : (((x + y + z) % 5 == 0) ? bricks : slate);
                        level.setBlock(p, ws, Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(p, air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // 2. Gothic side wall buttresses, iron-barred alcoves, and flickering redstone wall torches
        for (int x = MIN_X + 3; x <= MAX_X - 3; x += 5) {
            for (int side : new int[]{-1, 1}) {
                int wz = side < 0 ? MIN_Z + 1 : MAX_Z - 1;
                for (int y = FLOOR_Y + 1; y < CEIL_Y; y++) {
                    level.setBlock(new BlockPos(x, y, wz), y == FLOOR_Y + 1 ? cobble : bricks, Block.UPDATE_CLIENTS);
                }
                // Wall redstone torch facing inward
                Direction inward = side < 0 ? Direction.SOUTH : Direction.NORTH;
                int torchZ = wz + (side < 0 ? 1 : -1);
                level.setBlock(new BlockPos(x, FLOOR_Y + 5, torchZ),
                        Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, inward),
                        Block.UPDATE_CLIENTS);
                // Iron-bar niche between pillars
                if (x + 2 < MAX_X - 3) {
                    for (int y = FLOOR_Y + 4; y <= FLOOR_Y + 7; y++) {
                        level.setBlock(new BlockPos(x + 2, y, side < 0 ? MIN_Z : MAX_Z), ember, Block.UPDATE_CLIENTS);
                        level.setBlock(new BlockPos(x + 2, y, wz), bars, Block.UPDATE_CLIENTS);
                    }
                }
                // Floor candles along walls
                level.setBlock(new BlockPos(x + 1, FLOOR_Y + 1, torchZ), candle, Block.UPDATE_CLIENTS);
            }
        }

        // 3. Dramatic hanging chains from ceiling vault
        int[][] chainCoords = {
                {-238, -7}, {-238, 7}, {-232, -8}, {-232, 8},
                {-227, -6}, {-227, 6}, {-222, -9}, {-222, 9},
                {-235, -4}, {-235, 4}
        };
        for (int i = 0; i < chainCoords.length; i++) {
            int cx = chainCoords[i][0];
            int cz = chainCoords[i][1];
            int dropTo = FLOOR_Y + 6 + (i % 4);
            for (int y = CEIL_Y - 1; y >= dropTo; y--) {
                level.setBlock(new BlockPos(cx, y, cz), chain, Block.UPDATE_CLIENTS);
            }
            if (i % 3 == 0) {
                level.setBlock(new BlockPos(cx, dropTo - 1, cz), hangLantern, Block.UPDATE_CLIENTS);
            }
        }

        // 4. Central Monumental Tiered START / WALL SPEED / SETTINGS Altar (x = -221 .. -218)
        int altarX = -221;
        // Raised stone dais step
        for (int z = -5; z <= 5; z++) {
            level.setBlock(new BlockPos(altarX - 1, FLOOR_Y, z), bricks, Block.UPDATE_CLIENTS);
        }
        // Main jagged gothic tower backdrop
        for (int x = altarX; x <= altarX + 3; x++) {
            for (int z = -4; z <= 4; z++) {
                int maxH = FLOOR_Y + 10 - (Math.abs(z) == 4 ? 2 : 0) - (x == altarX ? 0 : -1);
                for (int y = FLOOR_Y + 1; y <= Math.min(CEIL_Y - 1, maxH); y++) {
                    BlockState bs = ((x + y + z) % 3 == 0) ? cobble : bricks;
                    level.setBlock(new BlockPos(x, y, z), bs, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Battlements cresting the altar
        for (int z = -4; z <= 4; z += 2) {
            level.setBlock(new BlockPos(altarX, FLOOR_Y + 11, z), wall, Block.UPDATE_CLIENTS);
        }
        // Accent candles & flanking torches on altar base
        level.setBlock(new BlockPos(altarX - 1, FLOOR_Y + 1, -4), candleWhite, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 1, FLOOR_Y + 1, 4), candleWhite, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 1, FLOOR_Y + 1, -5), candle, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 1, FLOOR_Y + 1, 5), candle, Block.UPDATE_CLIENTS);

        // ── Interactive 3D Glowing Monument Panels (facing WEST toward spawning players!) ──
        // Top giant START button (center at z=0, y=FLOOR_Y+6; visual banner spans z=-1..+1, y=6..7)
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 6, 0), Direction.WEST, LobbyPanelType.START);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 6, -1), Direction.WEST, LobbyPanelType.START);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 6, 1), Direction.WEST, LobbyPanelType.START);

        // WALL SPEED banner label
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 4, 0), Direction.WEST, LobbyPanelType.BANNER_SPEED);

        // 4 WALL SPEED selector tiles: SLOW | NORMAL | FAST | INSANE
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 3, -2), Direction.WEST, LobbyPanelType.SPEED_SLOW);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 3, -1), Direction.WEST, LobbyPanelType.SPEED_NORMAL);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 3, 1), Direction.WEST, LobbyPanelType.SPEED_FAST);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 3, 2), Direction.WEST, LobbyPanelType.SPEED_INSANE);
        // Quick MENU button right between NORMAL and FAST!
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 3, 0), Direction.WEST, LobbyPanelType.OPEN_MENU);

        // SETTINGS banner label
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 2, 0), Direction.WEST, LobbyPanelType.BANNER_SETTINGS);

        // 4 SETTINGS toggle tiles: PVP | SWITCHES | TRAPS | FUEL
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 1, -2), Direction.WEST, LobbyPanelType.TOGGLE_PVP);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 1, -1), Direction.WEST, LobbyPanelType.TOGGLE_SWITCHES);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 1, 1), Direction.WEST, LobbyPanelType.TOGGLE_TRAPS);
        placePanel(level, new BlockPos(altarX, FLOOR_Y + 1, 2), Direction.WEST, LobbyPanelType.CYCLE_FUEL);

        // 5. Left Flanking Wall: RULES Plaque (high) + dedicated flush DISPATCHER Role Wall (-Z)
        for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 6; y++) {
            for (int z = -9; z <= -7; z++) {
                level.setBlock(new BlockPos(altarX - 2, y, z), bricks, Block.UPDATE_CLIENTS);
            }
        }
        placePanel(level, new BlockPos(altarX - 2, FLOOR_Y + 4, -8), Direction.WEST, LobbyPanelType.RULES);

        // Flush 3-block-wide stone pilaster for DISPATCHER role plaque (facing SOUTH toward center aisle)
        for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 3; y++) {
            for (int x = altarX - 9; x <= altarX - 7; x++) {
                level.setBlock(new BlockPos(x, y, -10), bricks, Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(new BlockPos(altarX - 9, FLOOR_Y + 4, -10), wall, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 7, FLOOR_Y + 4, -10), wall, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 8, FLOOR_Y + 4, -10), warmLantern, Block.UPDATE_CLIENTS);
        placePanel(level, new BlockPos(altarX - 8, FLOOR_Y + 2, -10), Direction.SOUTH, LobbyPanelType.ROLE_DISPATCHER);
        // Decorative Sonar Console pedestal placed neatly beside (NOT blocking!) the plaque
        level.setBlock(new BlockPos(altarX - 5, FLOOR_Y + 1, -10), cobble, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 5, FLOOR_Y + 2, -10), ModBlocks.SONAR_CONSOLE.get().defaultBlockState(), Block.UPDATE_CLIENTS);

        // 6. Right Flanking Wall: INFO Plaque (high) + dedicated flush DIVER Role Wall (+Z)
        for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 6; y++) {
            for (int z = 7; z <= 9; z++) {
                level.setBlock(new BlockPos(altarX - 2, y, z), bricks, Block.UPDATE_CLIENTS);
            }
        }
        placePanel(level, new BlockPos(altarX - 2, FLOOR_Y + 4, 8), Direction.WEST, LobbyPanelType.INFO);

        // Flush 3-block-wide stone pilaster for DIVER role plaque (facing NORTH toward center aisle)
        for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 3; y++) {
            for (int x = altarX - 9; x <= altarX - 7; x++) {
                level.setBlock(new BlockPos(x, y, 10), bricks, Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(new BlockPos(altarX - 9, FLOOR_Y + 4, 10), wall, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 7, FLOOR_Y + 4, 10), wall, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 8, FLOOR_Y + 4, 10), soulLantern, Block.UPDATE_CLIENTS);
        placePanel(level, new BlockPos(altarX - 8, FLOOR_Y + 2, 10), Direction.NORTH, LobbyPanelType.ROLE_DIVER);
        // Decorative Tether Anchor pedestal placed neatly beside (NOT blocking!) the plaque
        level.setBlock(new BlockPos(altarX - 5, FLOOR_Y + 1, 10), cobble, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(altarX - 5, FLOOR_Y + 2, 10), ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), Block.UPDATE_CLIENTS);

        // Subtle warm lighting near spawn so the chamber feels atmospheric yet clearly legible
        level.setBlock(new BlockPos(SPAWN_POS.getX() - 2, FLOOR_Y + 1, -3), candleWhite, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(SPAWN_POS.getX() - 2, FLOOR_Y + 1, 3), candleWhite, Block.UPDATE_CLIENTS);
    }

    private static void placePanel(ServerLevel level, BlockPos pos, Direction facing, LobbyPanelType type) {
        BlockState state = ModBlocks.LOBBY_PANEL.get().defaultBlockState().setValue(LobbyPanelBlock.FACING, facing);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof LobbyPanelBlockEntity panel) {
            panel.setPanelType(type);
        }
    }
}
