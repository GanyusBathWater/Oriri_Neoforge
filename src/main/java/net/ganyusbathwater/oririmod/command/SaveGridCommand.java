package net.ganyusbathwater.oririmod.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.ganyusbathwater.oririmod.OririMod;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.fml.ModList;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class SaveGridCommand {

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("savegrid")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("we")
                        .then(Commands.argument("basename", StringArgumentType.word())
                                .executes(ctx -> executeWorldEdit(ctx, 48))
                                .then(Commands.argument("grid_size", IntegerArgumentType.integer(1, 1024))
                                        .executes(ctx -> executeWorldEdit(ctx, IntegerArgumentType.getInteger(ctx, "grid_size")))
                                )
                        )
                )
                .then(Commands.argument("pos1", BlockPosArgument.blockPos())
                        .then(Commands.argument("pos2", BlockPosArgument.blockPos())
                                .then(Commands.argument("basename", StringArgumentType.word())
                                        .executes(ctx -> execute(ctx, 48))
                                        .then(Commands.argument("grid_size", IntegerArgumentType.integer(1, 1024))
                                                .executes(ctx -> execute(ctx, IntegerArgumentType.getInteger(ctx, "grid_size")))
                                        )
                                )
                        )
                );
    }

    private static int execute(CommandContext<CommandSourceStack> ctx, int gridSize) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        BlockPos pos1 = BlockPosArgument.getLoadedBlockPos(ctx, "pos1");
        BlockPos pos2 = BlockPosArgument.getLoadedBlockPos(ctx, "pos2");
        String basename = StringArgumentType.getString(ctx, "basename");
        return saveGrid(source, pos1, pos2, basename, gridSize);
    }

    private static int executeWorldEdit(CommandContext<CommandSourceStack> ctx, int gridSize) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String basename = StringArgumentType.getString(ctx, "basename");

        if (!ModList.get().isLoaded("worldedit")) {
            source.sendFailure(Component.literal("WorldEdit is not installed."));
            return 0;
        }

        BlockPos[] bounds = getWorldEditSelection(player, source);
        if (bounds == null) {
            return 0;
        }
        return saveGrid(source, bounds[0], bounds[1], basename, gridSize);
    }

    private static BlockPos[] getWorldEditSelection(ServerPlayer player, CommandSourceStack source) {
        try {
            Class<?> adapterCls = Class.forName("com.sk89q.worldedit.neoforge.NeoForgeAdapter");
            Object wePlayer = adapterCls.getMethod("adaptPlayer", ServerPlayer.class).invoke(null, player);

            Class<?> weCls = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object weInst = weCls.getMethod("getInstance").invoke(null);
            Object sessionMgr = weCls.getMethod("getSessionManager").invoke(weInst);

            Class<?> sessionOwnerCls = Class.forName("com.sk89q.worldedit.session.SessionOwner");
            Object session = sessionMgr.getClass().getMethod("get", sessionOwnerCls).invoke(sessionMgr, wePlayer);

            Object weWorld = wePlayer.getClass().getMethod("getWorld").invoke(wePlayer);
            Class<?> weWorldCls = Class.forName("com.sk89q.worldedit.world.World");

            Object region;
            try {
                region = session.getClass().getMethod("getSelection", weWorldCls).invoke(session, weWorld);
            } catch (InvocationTargetException ite) {
                source.sendFailure(Component.literal("Incomplete or missing WorldEdit selection (set pos1 & pos2 first)."));
                return null;
            }

            if (region == null) {
                source.sendFailure(Component.literal("No WorldEdit selection found (set pos1 & pos2 first)."));
                return null;
            }

            Object minVec = region.getClass().getMethod("getMinimumPoint").invoke(region);
            Object maxVec = region.getClass().getMethod("getMaximumPoint").invoke(region);

            return new BlockPos[]{ toBlockPos(minVec), toBlockPos(maxVec) };
        } catch (Exception e) {
            source.sendFailure(Component.literal("Failed to read WorldEdit selection: " + e.getMessage()));
            return null;
        }
    }

    private static BlockPos toBlockPos(Object blockVec3) throws Exception {
        Class<?> cls = blockVec3.getClass();
        int x = invokeInt(cls, blockVec3, "x", "getBlockX", "getX");
        int y = invokeInt(cls, blockVec3, "y", "getBlockY", "getY");
        int z = invokeInt(cls, blockVec3, "z", "getBlockZ", "getZ");
        return new BlockPos(x, y, z);
    }

    private static int invokeInt(Class<?> cls, Object target, String... names) throws Exception {
        for (String name : names) {
            try {
                Method m = cls.getMethod(name);
                return ((Number) m.invoke(target)).intValue();
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new NoSuchMethodException("No coordinate getter found on " + cls.getName());
    }

    private static int saveGrid(CommandSourceStack source, BlockPos pos1, BlockPos pos2, String basename, int gridSize) {
        ServerLevel level = source.getLevel();
        StructureTemplateManager manager = level.getServer().getStructureManager();

        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());

        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        int height = maxY - minY + 1;
        int count = 0;

        for (int x = minX; x <= maxX; x += gridSize) {
            for (int z = minZ; z <= maxZ; z += gridSize) {
                int currentSizeX = Math.min(gridSize, maxX - x + 1);
                int currentSizeZ = Math.min(gridSize, maxZ - z + 1);

                BlockPos currentOrigin = new BlockPos(x, minY, z);
                BlockPos currentSize = new BlockPos(currentSizeX, height, currentSizeZ);

                ResourceLocation templateId = ResourceLocation.fromNamespaceAndPath(OririMod.MOD_ID, basename + "_" + (x - minX) + "_" + (z - minZ));
                StructureTemplate template = manager.getOrCreate(templateId);

                template.fillFromWorld(level, currentOrigin, currentSize, true, Blocks.STRUCTURE_VOID);
                manager.save(templateId);

                count++;
            }
        }

        final int finalCount = count;
        source.sendSuccess(() -> Component.literal("Saved " + finalCount + " structure files successfully for " + basename + "!"), true);
        return count;
    }
}
