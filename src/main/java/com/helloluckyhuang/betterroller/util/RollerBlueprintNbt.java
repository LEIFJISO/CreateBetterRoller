package com.helloluckyhuang.betterroller.util;

import com.helloluckyhuang.betterroller.CreateBetterRoller;
import com.simibubi.create.content.schematics.SchematicAndQuillItem;
import com.simibubi.create.content.schematics.SchematicExport;
import com.simibubi.create.foundation.utility.CreateLang;
import com.simibubi.create.foundation.utility.FilesHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.zip.GZIPInputStream;

public class RollerBlueprintNbt {
    public static final String ROAD_SURFACE_POSITION_KEY = "BetterRollerRoadSurfacePosition";
    public static final String EXTENSION_AXIS_KEY = "BetterRollerExtensionAxis";
    public static final String CENTER_OFFSET_KEY = "BetterRollerCenterOffset";
    public static final String FORWARD_DIRECTION_KEY = "BetterRollerForwardDirection";

    public record BlueprintMetadata(int roadSurfacePosition, byte extensionAxis, int centerOffset,
                                    byte forwardDirection) {}

    private RollerBlueprintNbt() {
    }

    public static CompoundTag read(Path path) throws IOException {
        try (DataInputStream stream = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(path, StandardOpenOption.READ))))) {
            return NbtIo.read(stream, NbtAccounter.create(0x20000000L));
        }
    }

    public static OptionalInt readRoadSurfacePosition(Path path) throws IOException {
        return getRoadSurfacePosition(read(path));
    }

    public static OptionalInt getRoadSurfacePosition(CompoundTag tag) {
        if (!tag.contains(ROAD_SURFACE_POSITION_KEY, Tag.TAG_INT))
            return OptionalInt.empty();
        return OptionalInt.of(tag.getInt(ROAD_SURFACE_POSITION_KEY));
    }

    public static byte getExtensionAxis(CompoundTag tag) {
        if (!tag.contains(EXTENSION_AXIS_KEY, Tag.TAG_BYTE))
            return 0;
        return tag.getByte(EXTENSION_AXIS_KEY);
    }

    public static int getCenterOffset(CompoundTag tag) {
        if (!tag.contains(CENTER_OFFSET_KEY, Tag.TAG_INT))
            return -1;
        return tag.getInt(CENTER_OFFSET_KEY);
    }

    public static byte getForwardDirection(CompoundTag tag) {
        if (!tag.contains(FORWARD_DIRECTION_KEY, Tag.TAG_BYTE))
            return -1;
        return tag.getByte(FORWARD_DIRECTION_KEY);
    }

    public static Optional<BlueprintMetadata> readMetadata(Path path) throws IOException {
        CompoundTag tag = read(path);
        OptionalInt rsp = getRoadSurfacePosition(tag);
        if (rsp.isEmpty())
            return Optional.empty();
        return Optional.of(new BlueprintMetadata(rsp.getAsInt(), getExtensionAxis(tag),
                getCenterOffset(tag), getForwardDirection(tag)));
    }

    public static SchematicExport.SchematicExportResult saveSchematic(Path dir, String fileName, boolean overwrite,
                                                                       Level level, BlockPos first, BlockPos second,
                                                                       int roadSurfacePosition,
                                                                       byte extensionAxis, int centerOffset,
                                                                       byte forwardDirection) {
        BoundingBox bb = BoundingBox.fromCorners(first, second);
        BlockPos origin = new BlockPos(bb.minX(), bb.minY(), bb.minZ());
        BlockPos bounds = new BlockPos(bb.getXSpan(), bb.getYSpan(), bb.getZSpan());

        StructureTemplate structure = new StructureTemplate();
        structure.fillFromWorld(level, origin, bounds, true, Blocks.AIR);
        CompoundTag data = structure.save(new CompoundTag());
        SchematicAndQuillItem.replaceStructureVoidWithAir(data);
        SchematicAndQuillItem.clampGlueBoxes(level,
                new AABB(Vec3.atLowerCornerOf(origin), Vec3.atLowerCornerOf(origin.offset(bounds))), data);
        data.putInt(ROAD_SURFACE_POSITION_KEY, roadSurfacePosition);
        data.putByte(EXTENSION_AXIS_KEY, extensionAxis);
        data.putInt(CENTER_OFFSET_KEY, centerOffset);
        data.putByte(FORWARD_DIRECTION_KEY, forwardDirection);

        if (fileName.isEmpty())
            fileName = CreateLang.translateDirect("schematicAndQuill.fallbackName").getString();
        if (!overwrite)
            fileName = FilesHelper.findFirstValidFilename(fileName, dir, "nbt");
        if (!fileName.endsWith(".nbt"))
            fileName += ".nbt";
        Path file = dir.resolve(fileName).toAbsolutePath();

        try {
            Files.createDirectories(dir);
            boolean overwritten = Files.deleteIfExists(file);
            try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.CREATE)) {
                NbtIo.writeCompressed(data, out);
            }
            return new SchematicExport.SchematicExportResult(file, dir, fileName, overwritten, origin, bounds);
        } catch (IOException e) {
            CreateBetterRoller.LOGGER.error("An error occurred while saving roller blueprint [" + fileName + "]", e);
            return null;
        }
    }
}
