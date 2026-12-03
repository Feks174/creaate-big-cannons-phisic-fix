package dev.feks.cbccompactmountfix.mixin;

import com.cubester.cbc_compact_mount.content.CompactCannonMountBlock;
import com.cubester.cbc_compact_mount.content.CompactCannonMountBlockEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * CBC 5.11.7 добавил в интерфейс ControlPitchContraption$Block абстрактный метод
 * markForReassembly(), но CBC: Compact Mount 1.2.2 собран под старый интерфейс и не
 * реализует его. Когда Create Simulated (через compat-миксин CBC) разбирает пушку
 * и вызывает blockController.markForReassembly(), падает AbstractMethodError и роняет
 * тик сервера (SwivelBearingBlockEntity.disassemble).
 *
 * Фикс: добавляем недостающий метод и повторяем поведение оригинальных монтировок CBC
 * (CannonMountBlockEntity / FixedCannonMountBlockEntity): выставляется флаг, на следующем
 * тике, если красный сигнал сборки ещё подан, пушка собирается заново. Флаг
 * сохраняется в NBT ("TryReassembling") так же, как в CBC.
 */
@Mixin(value = CompactCannonMountBlockEntity.class, remap = false)
public abstract class CompactCannonMountBlockEntityMixin {

    @Unique
    private boolean cbccompactmountfix$reassemble = false;

    public void markForReassembly() {
        this.cbccompactmountfix$reassemble = true;
    }

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void cbccompactmountfix$tick(CallbackInfo ci) {
        if (!this.cbccompactmountfix$reassemble)
            return;
        BlockEntity self = (BlockEntity) (Object) this;
        if (!(self.getLevel() instanceof ServerLevel slevel))
            return;
        this.cbccompactmountfix$reassemble = false;

        BlockState state = self.getBlockState();
        Direction assemblyDirection = state.getValue(CompactCannonMountBlock.FACING).getOpposite();
        BlockPos assemblyPos = self.getBlockPos().relative(assemblyDirection);
        if (slevel.getSignal(assemblyPos, assemblyDirection) <= 0)
            return;

        try {
            this.cbccompactmountfix$assemble();
            this.cbccompactmountfix$setLastException(null);
        } catch (AssemblyException e) {
            this.cbccompactmountfix$setLastException(e);
            try {
                self.getClass().getMethod("sendData").invoke(self);
            } catch (ReflectiveOperationException ignored) {
            }
        }
    }

    @Invoker("assemble")
    protected abstract void cbccompactmountfix$assemble() throws AssemblyException;

    @Accessor("lastException")
    public abstract void cbccompactmountfix$setLastException(AssemblyException exception);

    @Inject(method = "write(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;Z)V",
            at = @At("TAIL"), remap = false)
    private void cbccompactmountfix$write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
                                          CallbackInfo ci) {
        if (this.cbccompactmountfix$reassemble)
            tag.putBoolean("TryReassembling", true);
    }

    @Inject(method = "read(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;Z)V",
            at = @At("TAIL"), remap = false)
    private void cbccompactmountfix$read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
                                         CallbackInfo ci) {
        this.cbccompactmountfix$reassemble = tag.contains("TryReassembling");
    }
}
