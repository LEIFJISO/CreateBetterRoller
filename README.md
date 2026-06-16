# CreateBetterRoller Mod (Fork)

> **本 fork 的额外功能完全由 AI 编写，不保证任何可编辑性与可维护性，不保证会有任何更新。**

本 fork 基于 [Hello-LuckyHuang/CreateBetterRoller](https://github.com/Hello-LuckyHuang/CreateBetterRoller) 添加了蓝图的自定义延伸方向、自定义中心轴偏移和前进方向功能。

这是模组的 1.21.1 版本。

---

## 与原版 Mod 的区别

原版 Mod 的蓝图功能：
- 延伸方向由结构的长边自动决定，用户不可选择
- 打印中心轴固定在结构深度的几何中心（`depth / 2`），不可偏移
- 无前进方向概念，方块旋转始终从 +X 计算绝对角度

本 fork 新增：
1. **自定义延伸方向** — 用户可选择 X 轴 / Z 轴 / 自动（最长边）
2. **自定义中心轴偏移** — 用户可选择轨道中心线穿过结构横截面的哪个位置
3. **前进方向** — 用户可指定蓝图的朝向，确保在打印方向变化时方块旋转和中心轴映射正确

---

## 使用方法

### 蓝图创建流程

| 步骤 | 操作 | 说明 |
|------|------|------|
| 1 | 右键 | 选择第一个角点 |
| 2 | 右键 | 选择第二个角点（Ctrl+滚轮可调整选区） |
| 3 | 右键方块 | 选择路面高度（方块上表面作为路面位置） |
| 4 | R 键（可选） | 切换延伸方向：自动 → X 轴 → Z 轴 → 自动 |
| 5 | Shift+R（可选） | 切换前进方向：自动 → 正方向 → 负方向 → 自动 |
| 6 | 右键方块 | 选择中心轴位置（结构横向方向上的方块） |
| 6' | Shift+右键 | 跳过中心轴选择，使用默认值（几何中心） |
| 7 | 右键 | 弹出命名界面，保存蓝图 |

步骤 4 和 5 可在步骤 3 之后、步骤 7 之前的任意时刻操作，可反复切换。

### 按键绑定

| 按键 | 功能 | 说明 |
|------|------|------|
| R | 切换延伸方向 | 在选完路面高度后可用。循环切换自动/X 轴/Z 轴 |
| Shift+R | 切换前进方向 | 在选完路面高度后可用。循环切换自动/+X(东)/−X(西)/+Z(南)/−Z(北) |
| 右键 | 选择/确认 | 依次选择角点、路面高度、中心轴，最后打开保存界面 |
| Shift+右键 | 跳过/丢弃 | 在中心轴选择阶段跳过（使用默认），其他阶段丢弃选区 |
| Ctrl+滚轮 | 调整选区 | 滚轮对选区表面进行尺寸调整 |

所有按键均可在游戏设置 > 控制 > "压路机蓝图" 分类中重新绑定。

### 使用蓝图

1. 将保存的蓝图文件通过蓝图桌写入空白压路机蓝图
2. 将成品压路机蓝图放入压路机的过滤槽
3. 压路机会在铺路时按蓝图打印结构

**注意：蓝图中最好不要带有可旋转方块或旋转后材质变化大的方块（如楼梯、横直原木等），因为在转向时这些方块的旋转会被机械地处理。**

---

## 技术细节：修改的文件与函数

### 新增文件

#### `client/ModKeys.java`
- 注册两个 `KeyMapping`：`TOGGLE_EXTENSION_DIRECTION`（R）和 `TOGGLE_FORWARD_DIRECTION`（Shift+R）
- 使用 NeoForge 的 `KeyConflictContext.IN_GAME` 和 `KeyModifier.SHIFT` 处理按键冲突

### 修改的文件

#### `SchematicTemplate.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| 构造函数 | 支持新参数 | 新增 `(Path, int, boolean, byte, int, byte)` 重载，接收 `extensionAxis`、`centerOffset`、`forwardDirection` |
| `parseStructureNBT()` | 支持自定义延伸方向 | 旋转判断从 `z > x` 改为 `switch(extensionAxis)`；存储 `this.rotated` 标志 |
| `parseBlocks()` | 与旋转逻辑一致 | 新增 `boolean rotateZToX` 参数，不再内部重复判断 |
| `getBlockState()` | 支持自定义中心轴 | 中心偏移从 `getDepth()/2.0` 改为 `effectiveCenter`（基于 `centerOffset`） |
| 新增字段 | 存储新配置 | `extensionAxis`、`centerOffset`、`forwardDirection`、`rotated` |
| 新增方法 | 供外部读取 | `getForwardDirection()`、`isRotated()` |

#### `RollerBlueprintNbt.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| `saveSchematic()` | 保存新配置 | 新增 `extensionAxis`、`centerOffset`、`forwardDirection` 参数，写入 3 个新 NBT 标签 |
| 新增方法 | 读取新配置 | `getExtensionAxis()`、`getCenterOffset()`、`getForwardDirection()`、`readMetadata()` |
| 新增常量 | NBT 键名 | `EXTENSION_AXIS_KEY`、`CENTER_OFFSET_KEY`、`FORWARD_DIRECTION_KEY` |
| 新增 record | 聚合元数据 | `BlueprintMetadata(int, byte, int, byte)` |

#### `RollerBlueprintAndQuillHandler.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| `onMouseInput()` | 新增中心轴选择步骤 | 状态机增加 `centerAxisOffset` 阶段；Shift+右键跳过；选完后显示前进方向提示 |
| `mouseScrolled()` | 调整选区时重置中心轴 | 添加 `centerAxisOffset = null` |
| `discard()` | 重置新字段 | 清除 `extensionAxis`、`centerAxisOffset`、`forwardDirection` |
| `tick()` | 中心轴视觉反馈 | 渲染黄色中心轴高亮面 |
| `saveSchematic()` | 传递新参数 | 调用 `resolveForwardDirection()` 自动推断前进方向，传递所有新参数 |
| 新增方法 | 功能实现 | `toggleExtensionDirection()`、`toggleForwardDirection()`、`resolveForwardDirection()`、`getCenterAxisBox()`、`getCenterAxisLayerBox()` |

#### `RollerBlueprintAndQuillItem.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| 新增 `isLateralZ()` | 判断横向轴方向 | 根据 `extensionAxis` 和结构尺寸确定横向轴是 Z 还是 X |
| 新增 `getCenterAxisOffset()` | 计算中心轴偏移 | 将用户选择的世界坐标转换为旋转后坐标系的深度轴索引 |

#### `RollerMovementBehaviourMixin.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| `forEachSchematicTarget()` | 修正横向映射和方块旋转 | 新增 `Vec3 actualMotion` 参数；使用 `forwardDirection` 计算 `baseFlip`，`context.motion` 检测轨道参数方向反转，两者 XOR 得到最终翻转；方块旋转改为相对旋转 |
| `rotateBlockState()` | 支持相对旋转 | 参数从 `Vec3 tangent` 改为 `Rotation rotation`，不再内部计算 |
| `loadSchematic()` | 读取新元数据 | 使用 `readMetadata()` 替代 `readRoadSurfacePosition()`，传递所有参数给 `SchematicTemplate` |
| 已移除 | 不再需要 | `rotationFromPositiveX()`、`horizontalUnit()`、`readRoadSurfacePosition()` |
| 新增方法 | 新逻辑 | `quarterTurns()`、`relativeRotation()`、`getForwardVec()`、`readMetadata()` |

#### `RollerBlueprintClientEvents.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| `onClientTick()` | 处理新按键 | 添加 `TOGGLE_FORWARD_DIRECTION` 和 `TOGGLE_EXTENSION_DIRECTION` 的 `consumeClick()` |

#### `CreateBetterRollerClient.java`

| 函数 | 修改原因 | 修改内容 |
|------|---------|---------|
| 构造函数 | 注册按键 | 新增 `IEventBus` 参数，调用 `ModKeys.registerKeyMappings()` |

#### 语言文件 (`zh_cn.json` / `en_us.json`)

新增约 18 条翻译键，涵盖延伸方向、中心轴、前进方向、按键分类和提示信息。

---

## NBT 数据格式

蓝图文件（.nbt）中新增的标签：

| 标签名 | 类型 | 含义 | 缺失时默认值 |
|--------|------|------|-------------|
| `BetterRollerExtensionAxis` | byte | 0=自动, 1=X轴, 2=Z轴 | 0（自动） |
| `BetterRollerCenterOffset` | int | 中心轴在深度轴上的体素索引 | -1（使用 depth/2） |
| `BetterRollerForwardDirection` | byte | 0=+X, 1=-X, 2=+Z, 3=-Z | -1（非旋转默认+X，旋转默认+Z） |

旧版本蓝图文件（无这些标签）完全兼容，行为与原版一致。

---

## 说明

本模组部分代码参考[机械动力](https://github.com/Creators-of-Create/Create)模组编写
