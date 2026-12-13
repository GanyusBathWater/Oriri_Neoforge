package net.ganyusbathwater.oririmod.block.entity;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.ganyusbathwater.oririmod.block.custom.EmissiveClockerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayDeque;
import java.util.PriorityQueue;

public class EmissiveClockerBlockEntity extends BlockEntity {
    public enum Mode {
        REPEATER, PULSE, CLOCK
    }

    private static class StateChange implements Comparable<StateChange> {
        long triggerTime;
        boolean lit;

        StateChange(long triggerTime, boolean lit) {
            this.triggerTime = triggerTime;
            this.lit = lit;
        }

        @Override
        public int compareTo(StateChange o) {
            return Long.compare(this.triggerTime, o.triggerTime);
        }
    }

    private Mode mode = Mode.REPEATER;
    private int delay = 20;
    private int timeOn = 20;
    private int timeOff = 20;
    private boolean useSeconds = false;

    private boolean lastInputState = false;
    private final PriorityQueue<StateChange> queue = new PriorityQueue<>();

    public EmissiveClockerBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.EMISSIVE_CLOCKER_BE.get(), pos, blockState);
    }

    public Mode getMode() { return mode; }
    public int getDelay() { return delay; }
    public int getTimeOn() { return timeOn; }
    public int getTimeOff() { return timeOff; }
    public boolean isUseSeconds() { return useSeconds; }

    public void setConfig(Mode mode, int delay, int timeOn, int timeOff, boolean useSeconds, boolean emitLight) {
        applyConfigWithoutTrigger(mode, delay, timeOn, timeOff, useSeconds, emitLight);
        refreshInputPower();
    }

    private void applyConfigWithoutTrigger(Mode mode, int delay, int timeOn, int timeOff, boolean useSeconds, boolean emitLight) {
        this.mode = mode;
        this.delay = Math.max(1, delay);
        this.timeOn = Math.max(1, timeOn);
        this.timeOff = Math.max(1, timeOff);
        this.useSeconds = useSeconds;
        resetState();
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState currentState = getBlockState();
            if (currentState.getValue(EmissiveClockerBlock.EMIT_LIGHT) != emitLight) {
                currentState = currentState.setValue(EmissiveClockerBlock.EMIT_LIGHT, emitLight);
                level.setBlock(getBlockPos(), currentState, 3);
            } else {
                level.sendBlockUpdated(getBlockPos(), currentState, currentState, 3);
            }
        }
    }

    private void refreshInputPower() {
        if (level != null && !level.isClientSide()) {
            BlockState currentState = getBlockState();
            if (currentState.getBlock() instanceof EmissiveClockerBlock clockerBlock) {
                onNeighborUpdate(clockerBlock.isReceivingPower(level, getBlockPos(), currentState));
            }
        }
    }

    private void resetState() {
        queue.clear();
        lastInputState = false;
        if (level != null && !level.isClientSide) {
            BlockState currentState = getBlockState();
            if (currentState.getValue(EmissiveClockerBlock.LIT)) {
                BlockState newState = currentState.setValue(EmissiveClockerBlock.LIT, false);
                level.setBlock(getBlockPos(), newState, 3);
                EmissiveClockerBlock.updateOutputNeighbors(level, getBlockPos(), newState);
            }
        }
    }

    public static int applyConfigToGrid(ServerLevel level, BlockPos origin, Mode mode, int delay, int timeOn,
                                          int timeOff, boolean useSeconds, boolean emitLight) {
        final int maxVisited = 2048;
        final int maxClockers = 256;

        LongOpenHashSet visited = new LongOpenHashSet();
        ArrayDeque<BlockPos> bfs = new ArrayDeque<>();
        ArrayDeque<EmissiveClockerBlockEntity> foundClockers = new ArrayDeque<>();
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        visited.add(origin.asLong());
        bfs.add(origin.immutable());

        while (!bfs.isEmpty() && visited.size() < maxVisited && foundClockers.size() < maxClockers) {
            BlockPos current = bfs.poll();
            if (!level.isLoaded(current)) continue;

            BlockState currentState = level.getBlockState(current);
            boolean isClocker = currentState.getBlock() instanceof EmissiveClockerBlock;
            boolean isRedstoneNode = isClocker || isRedstoneGridComponent(currentState);

            if (isClocker && level.getBlockEntity(current) instanceof EmissiveClockerBlockEntity clocker) {
                foundClockers.add(clocker);
            }

            // Only expand from clockers or redstone components; solid conductors act only as 1-hop bridges
            // so we never flood-fill through stone walls or floors.
            if (!isRedstoneNode) {
                continue;
            }

            Direction blockedBackDir = isClocker
                    ? currentState.getValue(EmissiveClockerBlock.FACING).getOpposite()
                    : (currentState.getBlock() instanceof DiodeBlock
                            ? currentState.getValue(DiodeBlock.FACING)
                            : null);

            for (Direction dir : Direction.values()) {
                // Never propagate backward into the input face (where signals come from)
                if (dir == blockedBackDir) continue;

                mutable.setWithOffset(current, dir);
                long key = mutable.asLong();
                if (visited.contains(key) || !level.isLoaded(mutable)) continue;

                BlockState neighborState = level.getBlockState(mutable);
                if (neighborState.isAir()) continue;

                if (neighborState.getBlock() instanceof EmissiveClockerBlock) {
                    // Only enter downstream clockers through their input face (FACING.getOpposite())
                    Direction neighborInputFace = neighborState.getValue(EmissiveClockerBlock.FACING).getOpposite();
                    if (neighborInputFace == dir.getOpposite()) {
                        visited.add(key);
                        bfs.add(mutable.immutable());
                    }
                } else if (isRedstoneGridComponent(neighborState)
                        || neighborState.isRedstoneConductor(level, mutable)) {
                    visited.add(key);
                    bfs.add(mutable.immutable());
                }
            }
        }

        // Pass 1: apply config & reset all clockers to OFF first so none trigger off a still-lit neighbor
        for (EmissiveClockerBlockEntity clocker : foundClockers) {
            clocker.applyConfigWithoutTrigger(mode, delay, timeOn, timeOff, useSeconds, emitLight);
        }
        // Pass 2: re-evaluate input power once all clockers are cleanly reset
        for (EmissiveClockerBlockEntity clocker : foundClockers) {
            clocker.refreshInputPower();
        }

        return foundClockers.size();
    }

    private static boolean isRedstoneGridComponent(BlockState state) {
        Block block = state.getBlock();
        return state.isSignalSource()
                || block instanceof RedStoneWireBlock
                || block instanceof DiodeBlock
                || block instanceof RedstoneLampBlock
                || block instanceof PistonBaseBlock
                || block instanceof NoteBlock
                || block instanceof DoorBlock
                || block instanceof TrapDoorBlock
                || block instanceof HopperBlock
                || block instanceof SculkSensorBlock
                || block == Blocks.DISPENSER
                || block == Blocks.DROPPER
                || block == Blocks.TNT;
    }

    public void onNeighborUpdate(boolean isPowered) {
        if (isPowered == lastInputState) return;
        lastInputState = isPowered;

        if (level == null || level.isClientSide) return;
        long currentTime = level.getGameTime();

        if (mode == Mode.REPEATER) {
            int delayTicks = useSeconds ? delay * 20 : delay;
            StateChange next = new StateChange(currentTime + delayTicks, isPowered);
            queue.add(next);
            if (queue.peek() == next || !level.getBlockTicks().hasScheduledTick(getBlockPos(), getBlockState().getBlock())) {
                level.scheduleTick(getBlockPos(), getBlockState().getBlock(), delayTicks);
            }
        } else if (mode == Mode.PULSE) {
            if (isPowered) {
                if (queue.isEmpty() && !getBlockState().getValue(EmissiveClockerBlock.LIT)) {
                    int delayTicks = useSeconds ? delay * 20 : delay;
                    int onTicks = useSeconds ? timeOn * 20 : timeOn;
                    queue.add(new StateChange(currentTime + delayTicks, true));
                    queue.add(new StateChange(currentTime + delayTicks + onTicks, false));
                    level.scheduleTick(getBlockPos(), getBlockState().getBlock(), delayTicks);
                }
            }
        } else if (mode == Mode.CLOCK) {
            if (isPowered) {
                if (queue.isEmpty() && !getBlockState().getValue(EmissiveClockerBlock.LIT)) {
                    int delayTicks = useSeconds ? delay * 20 : delay;
                    queue.add(new StateChange(currentTime + delayTicks, true));
                    level.scheduleTick(getBlockPos(), getBlockState().getBlock(), delayTicks);
                }
            } else {
                resetState();
            }
        }
        setChanged();
    }

    public void onScheduledTick() {
        if (level == null || level.isClientSide) return;

        long currentTime = level.getGameTime();
        boolean stateChanged = false;
        Boolean finalState = null;

        while (!queue.isEmpty() && queue.peek().triggerTime <= currentTime) {
            StateChange sc = queue.poll();
            finalState = sc.lit;
            stateChanged = true;
        }

        if (stateChanged && finalState != null) {
            if (mode == Mode.CLOCK) {
                if (finalState) {
                    int onTicks = useSeconds ? timeOn * 20 : timeOn;
                    queue.add(new StateChange(currentTime + onTicks, false));
                } else if (lastInputState) {
                    int offTicks = useSeconds ? timeOff * 20 : timeOff;
                    queue.add(new StateChange(currentTime + offTicks, true));
                }
            }

            // Schedule the next pending transition BEFORE setLitState so that this block's OFF tick
            // gets an earlier sub-tick order than any downstream neighbor's ON tick on the same game tick.
            if (!queue.isEmpty()) {
                long nextDelay = queue.peek().triggerTime - currentTime;
                level.scheduleTick(getBlockPos(), getBlockState().getBlock(), (int) Math.max(1, nextDelay));
            }

            setLitState(finalState);
            setChanged();
        } else if (!queue.isEmpty()) {
            long nextDelay = queue.peek().triggerTime - currentTime;
            level.scheduleTick(getBlockPos(), getBlockState().getBlock(), (int) Math.max(1, nextDelay));
        }
    }

    private void setLitState(boolean lit) {
        if (level != null) {
            BlockState currentState = getBlockState();
            if (currentState.getValue(EmissiveClockerBlock.LIT) != lit) {
                BlockState newState = currentState.setValue(EmissiveClockerBlock.LIT, lit);
                level.setBlock(getBlockPos(), newState, 3);
                EmissiveClockerBlock.updateOutputNeighbors(level, getBlockPos(), newState);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Mode", mode.ordinal());
        tag.putInt("Delay", delay);
        tag.putInt("TimeOn", timeOn);
        tag.putInt("TimeOff", timeOff);
        tag.putBoolean("UseSeconds", useSeconds);
        tag.putBoolean("LastInput", lastInputState);
        
        ListTag queueList = new ListTag();
        for (StateChange sc : queue) {
            CompoundTag c = new CompoundTag();
            c.putLong("Time", sc.triggerTime);
            c.putBoolean("Lit", sc.lit);
            queueList.add(c);
        }
        tag.put("Queue", queueList);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Mode")) mode = Mode.values()[tag.getInt("Mode")];
        if (tag.contains("Delay")) delay = tag.getInt("Delay");
        if (tag.contains("TimeOn")) timeOn = tag.getInt("TimeOn");
        if (tag.contains("TimeOff")) timeOff = tag.getInt("TimeOff");
        if (tag.contains("UseSeconds")) useSeconds = tag.getBoolean("UseSeconds");
        if (tag.contains("LastInput")) lastInputState = tag.getBoolean("LastInput");
        
        queue.clear();
        if (tag.contains("Queue")) {
            ListTag queueList = (ListTag) tag.get("Queue");
            if (queueList != null) {
                for (int i = 0; i < queueList.size(); i++) {
                    CompoundTag c = queueList.getCompound(i);
                    queue.add(new StateChange(c.getLong("Time"), c.getBoolean("Lit")));
                }
            }
        }
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }
}
