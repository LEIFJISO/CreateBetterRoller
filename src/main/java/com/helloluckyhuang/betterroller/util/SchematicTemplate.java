package com.helloluckyhuang.betterroller.util;

import com.helloluckyhuang.betterroller.CreateBetterRoller;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.StructureTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.GZIPInputStream;

public class SchematicTemplate {
    protected VoxelGrid voxelGrid;

    public int getHeightOffset() {
        return heightOffset;
    }

    protected int heightOffset = -1;
    protected byte extensionAxis = 0;
    protected int centerOffset = -1;
    protected byte forwardDirection = -1;
    protected boolean rotated = false;

    public byte getForwardDirection() {
        return forwardDirection;
    }

    public boolean isRotated() {
        return rotated;
    }

    public SchematicTemplate(Path path, int heightOffset) {
        this(path, heightOffset, true);
    }

    public SchematicTemplate(Path path, int heightOffset, boolean searchDeck) {
        this(path, heightOffset, searchDeck, (byte) 0, -1, (byte) -1);
    }

    public SchematicTemplate(Path path, int heightOffset, boolean searchDeck, byte extensionAxis, int centerOffset,
                             byte forwardDirection) {
        this.extensionAxis = extensionAxis;
        this.centerOffset = centerOffset;
        this.forwardDirection = forwardDirection;
        try (DataInputStream stream = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(path, StandardOpenOption.READ))))) {
            CompoundTag rootTag = NbtIo.read(stream, NbtAccounter.create(0x20000000L));
            voxelGrid = parseStructureNBT(rootTag);
        } catch (Exception e) {
            CreateBetterRoller.LOGGER.error("load err", e);
        }

        this.heightOffset = heightOffset;

        if (searchDeck)
            searchDeck();
    }

    public SchematicTemplate(CompoundTag nbt, int heightOffset) {
        this(nbt, heightOffset, true);
    }

    public SchematicTemplate(CompoundTag nbt, int heightOffset, boolean searchDeck) {
        voxelGrid = parseStructureNBT(nbt);

        this.heightOffset = heightOffset;

        if (searchDeck)
            searchDeck();
    }

    public int getWidth() {return voxelGrid.getWidth();}
    public int getHeight() {return voxelGrid.getHeight();}
    public int getDepth() {return voxelGrid.getDepth();}

    public int getUpperBound() {
        return voxelGrid.getHeight() - heightOffset + 1;
    }

    public int getLowerBound() {
        return -(heightOffset + 1);
    }

    public BlockState getBlockState(double x, double y, double z) {
        int originalX = Math.floorMod((int) Math.floor(x), getWidth());

        int originalY = (int) Math.ceil(y + heightOffset);
        double effectiveCenter = (centerOffset >= 0) ? centerOffset + 0.5 : getDepth() / 2.0;
        int originalZ = (int) Math.floor(z + effectiveCenter);

        // 重复最底层方块
        if (originalY < 0)
            originalY = 0;

        return voxelGrid.getBlockState(originalX, originalY, originalZ);
    }

    private void searchDeck() {
        var palette = voxelGrid.getPalette();

        for (int i = 0; i < voxelGrid.getWidth(); i++) {
            for (int j = 0; j < voxelGrid.getHeight(); j++) {
                for (int k = 0; k < voxelGrid.getDepth(); k++) {
                    int index = voxelGrid.getVoxel(i, j, k);
                    if (index != -1 && palette.get(index).is(AllBlocks.TRACK)) {
                        heightOffset = j;
                        return;
                    }
                }
            }
        }
    }

    /**
     * 解析结构 NBT 数据
     */
    private VoxelGrid parseStructureNBT(CompoundTag rootTag) {
        if (rootTag == null) return null;

        ListTag sizeTag = rootTag.getList("size", Tag.TAG_INT);
        int x = sizeTag.getInt(0), y = sizeTag.getInt(1), z = sizeTag.getInt(2);
        BlockPos size = new BlockPos(x, y, z);
        boolean rotateZToX = switch (extensionAxis) {
            case 1 -> false;
            case 2 -> true;
            default -> z > x;
        };
        this.rotated = rotateZToX;

        List<BlockState> palette = parsePalette(rootTag.getList("palette", Tag.TAG_COMPOUND));
        if (rotateZToX)
            palette = rotatePalette(palette, Rotation.COUNTERCLOCKWISE_90);

        int[][][] voxelGrid = parseBlocks(rootTag.getList("blocks", Tag.TAG_COMPOUND), size, rotateZToX);

        if (rotateZToX)
            size = new BlockPos(size.getZ(), size.getY(), size.getX());

        return new VoxelGrid(palette, voxelGrid, size);
    }

    /**
     * 解析调色板
     */
    private List<BlockState> parsePalette(ListTag paletteTag) {
        List<BlockState> palette = new ArrayList<>();

        // 索引 0 总是代表空位
        palette.add(Blocks.STRUCTURE_VOID.defaultBlockState());

        for (int i = 0; i < paletteTag.size(); i++) {
            CompoundTag blockTag = paletteTag.getCompound(i);
            BlockState blockState = parseBlockState(blockTag);
            palette.add(blockState);
        }

        return palette;
    }

    private List<BlockState> rotatePalette(List<BlockState> palette, Rotation rotation) {
        List<BlockState> rotated = new ArrayList<>(palette.size());
        for (BlockState state : palette)
            rotated.add(new StructureTransform(BlockPos.ZERO, Direction.Axis.Y, rotation, Mirror.NONE).apply(state));
        return rotated;
    }

    /**
     * 解析单个方块状态
     */
    private BlockState parseBlockState(CompoundTag blockTag) {
        try {
            String blockName = blockTag.getString("Name");
            ResourceLocation blockId = ResourceLocation.parse(blockName);
            Block block = BuiltInRegistries.BLOCK.get(blockId);

            BlockState blockState = block.defaultBlockState();

            // 解析方块属性（如果有）
            if (blockTag.contains("Properties", Tag.TAG_COMPOUND)) {
                CompoundTag propertiesTag = blockTag.getCompound("Properties");
                blockState = applyProperties(blockState, propertiesTag);
            }

            return blockState;
        } catch (Exception e) {
            CreateBetterRoller.LOGGER.error(e.getMessage());
            return Blocks.AIR.defaultBlockState();
        }
    }

    /**
     * 应用方块属性
     */
    private BlockState applyProperties(BlockState blockState, CompoundTag propertiesTag) {
        BlockState resultState = blockState;

        for (String propertyName : propertiesTag.getAllKeys()) {
            String propertyValue = propertiesTag.getString(propertyName);

            // 查找对应的方块属性
            Optional<Property<?>> property = findProperty(blockState, propertyName);

            if (property.isPresent()) {
                resultState = setPropertyValue(resultState, property.get(), propertyValue);
            }
        }

        return resultState;
    }

    /**
     * 查找方块属性
     */
    private Optional<Property<?>> findProperty(BlockState blockState, String propertyName) {
        return blockState.getProperties().stream()
                .filter(prop -> prop.getName().equals(propertyName))
                .findFirst();
    }

    /**
     * 设置方块属性值
     */
    private <T extends Comparable<T>> BlockState setPropertyValue(
            BlockState blockState, Property<T> property, String value) {

        Optional<T> propertyValue = property.getValue(value);
        if (propertyValue.isPresent()) {
            return blockState.setValue(property, propertyValue.get());
        } else {
            throw new IllegalArgumentException(
                    "无效的属性值: " + value + " 对于属性: " + property.getName());
        }
    }

    /**
     * 解析方块数据并构建体素网格
     */
    private int[][][] parseBlocks(ListTag blocksTag, BlockPos size, boolean rotateZToX) {
        int[][][] voxelGrid = new int[size.getX()][size.getY()][size.getZ()];

        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    voxelGrid[x][y][z] = 0;
                }
            }
        }

        for (int i = 0; i < blocksTag.size(); i++) {
            CompoundTag blockTag = blocksTag.getCompound(i);

            ListTag posTag = blockTag.getList("pos", Tag.TAG_INT);
            int x = posTag.getInt(0);
            int y = posTag.getInt(1);
            int z = posTag.getInt(2);

            int state = blockTag.getInt("state");

            if (x >= 0 && x < size.getX() && y >= 0 && y < size.getY() && z >= 0 && z < size.getZ()) {
                voxelGrid[x][y][z] = state + 1;
            }
        }

        if (rotateZToX) {
            voxelGrid = rotateZToPositiveX(voxelGrid);
        }

        return voxelGrid;
    }

    private static int[][][] rotateZToPositiveX(int[][][] original) {
        if (original == null || original.length == 0 || original[0].length == 0 || original[0][0].length == 0) {
            return new int[0][0][0];
        }

        // 获取原始数组的维度大小
        int xSize = original.length;
        int ySize = original[0].length;
        int zSize = original[0][0].length;

        // Rotate original +Z onto internal +X.
        int[][][] rotated = new int[zSize][ySize][xSize];

        for (int x = 0; x < xSize; x++) {
            for (int y = 0; y < ySize; y++) {
                for (int z = 0; z < zSize; z++) {
                    rotated[z][y][xSize - 1 - x] = original[x][y][z];
                }
            }
        }

        return rotated;
    }
}
