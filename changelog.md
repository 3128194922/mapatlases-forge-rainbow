# 1.20-7.16.0

- 项目改为纯 Forge 1.20.1（ForgeGradle 6 + MixinGradle），删除 Architectury、
  `common`/`fabric` 多平台层与 access widener，改用 access transformer。
- 客户端地图数据改为**整个会话保留**：不再在离开视口时从 `ClientLevel.mapData`
  删除地图，修复小地图跨地图边界闪烁、走远后标记消失、返回旧区域地形空白的问题。
- 服务端每 tick 更新玩家所在 3×3 地图格，不再只更新贴边的邻格；修复跨地图边界
  128 格范围内地形长期不填充。
- 地下分层地图不再被错误标记为“已填满”，空白洞穴层会正常进入高优先级更新队列。
- 共享地图数据改用颜色/装饰并集合并：canonical mapId 为空时不会再把已探索地图
  重定向成空图；同一区域的探索进度不会因共享而丢失。
- 地图更新改回主线程执行，删除多线程更新开关，避免 `HoldingPlayer`/装饰表竞态。
- 修图册 HUD：Curios 槽位为空时回退到主手/副手/快捷栏；删除会周期性释放地图纹理的
  `map_texture_cache_size` 逻辑。
- 协议版本保持 9；客户端与服务端需同时更新。

# 1.20-7.15.9

- 大地图改为读取当前层的完整地图索引，不再只显示服务器窗口内的地图；打开大地图后
  可平移/缩放到所有已探索区域，不再受 `atlas_window_max_maps`（默认 512）限制。
- 大地图先获取全部地图格元数据，再按当前视野分批请求完整颜色；离开视野的地图不会被
  无限制加载。大地图关闭后释放未在当前窗口使用的地图数据。
- 大地图最大缩放从 20 提升到 48，打开时按全部已探索地图的边界自动适配视野。
- 网络协议版本 `8 -> 9`；客户端与服务端需同时更新。

# 1.20-7.15.8

- 修复走远后再回到旧区域时，地图册里已探索区域变空白：窗口化地图册离开窗口会释放
  客户端地图数据，而原版只补发“有变化”的地图补丁。现在客户端会主动请求缺失地图的
  完整颜色数据（每批 64 张、10 tick 间隔），服务端校验索引后重新发送完整地图。
- 重新登录、切维度或从书本地图查看时同样会触发完整同步，不再依赖地图是否刚好变脏。
- 网络协议版本 `7 -> 8`；客户端与服务端需同时更新。

# 1.20-7.15.7

- 修复生物雷达按钮显示为黑紫块：1.20.1 没有 `compass.png`（只有 `compass_00~31`
  动画帧），改为直接渲染指南针物品。

# 1.20-7.15.6

- 生物雷达按钮移到图册界面（大地图）右侧、剪刀按钮正下方，改用指南针贴图；
  关闭时图标压暗，悬停描边。

# 1.20-7.15.5

- 生物雷达改为大地图左上角的开关按钮；移除 `J` 热键（旧按键绑定自动失效，无副作用）。
- 修复小地图开启“随玩家旋转”时标记错位：实体标记现在与地图使用同一旋转角度。
- 地图旋转改用 partialTick 插值朝向，不再比玩家箭头/标记慢一 tick。
- 关闭“跟随玩家”时，地图吸附改用插值坐标，避免箭头与地图错开。

# 1.20-7.15.4

- 修复小地图在窗口刷新帧缩小：`globalScale` 改到 `initialize` 之后计算，重建窗口/重选地图时不再有一帧按 scale 1 绘制。
- 地图标记文字统一为原版命名牌风格：半透明黑底、白色无阴影文字（路径点/传送石碑/死亡点/实体名）。
- 修复大地图路径点颜色不生效：颜色写入装饰名称样式，客户端按键位丢失后仍能恢复 8 色 pin。
- 未命名传送石碑在地图上显示默认“传送石碑”标签，与路径点使用同一套标签绘制和缩放。
- 创造模式点击传送石碑或死亡点传送不再要求/消耗传送卷轴或末影珍珠。
- 小地图背景改用 map_background.png，保留透明像素，移除额外黑边框。
- 实体标记按 boss/hostile/neutral/passive 使用 map_marker 像素素材。
- 左键路径点改用 8 色 pin 素材，支持色板与 1-8 快捷键选色。
- 死亡点用 pin.png 标记，点击消耗末影珍珠返回。
- 联动 Waystones：显示已激活传送石碑，点击消耗 waystones:warp_scroll。
- 移除旧的 Shift+左键坐标传送；鼠标悬停死亡点/石碑显示“点此传送”，左键消耗物品传送。
- 地图上直接显示已激活传送石碑的名称、最近一次死亡点和自定义实体名称。
- 放置路径点时弹出名称输入框，名称会跟随标记显示；空名称保留颜色默认名。
- 死亡点只保留最近一次；旧的多点存档会自动收敛为最新一条。
- 无 Supplementaries 时自动按 16 格高度带生成并切换地下分层地图，支持书本地图层级按钮与切层快捷键。
- 地图册达到 `max_map_count` 后不再预先创建地图数据，避免满册/添加失败时每 tick 生成废弃地图导致内存膨胀。
- 地图创建失败增加 200 tick 冷却；客户端每 tick 最多重试 32 个未同步地图。
- 新增 `map_texture_cache_size`（默认 64）：关闭地图册/小地图切换后释放旧地图纹理，
  不再让 MapRenderer 永久缓存每一张看过的地图。
- 新增世界级 `MapRegionRegistry`：同一维度/比例尺/地图格/层级只保留一个 mapId，
  多个玩家/多本地图册共享同一份地图数据；已有重复地图在加入地图册时自动归一。
- 地图册改为 `ICurioItem.curioTick` 驱动服务端更新；装备在 Curios 时跳过
  `PlayerTickEvent`，非 Curios 场景仍保留玩家 tick 兜底。新增 `shared_map_data` 配置。
- 完全移除 `PlayerTickEvent`：快捷栏/副手/背包地图册改由 `Item.inventoryTick` 驱动，
  Curios 槽位由 `ICurioItem.curioTick` 驱动；客户端 HUD 改由 `ClientTickEvent` 刷新。
- 无限地图册：外置 `map_atlases_index.dat` 元数据索引，地图册 NBT 只保留 `atlas_id`
  与窗口地图；客户端只加载/同步当前窗口，旧窗口地图数据自动释放。
- 新增 `atlas_window_cells`、`atlas_window_max_maps`；`max_map_count=-1` 表示不限制。
  新增 `C2SRequestAtlasWindowPacket` 供书本地图/跨维度按视口请求地图窗口。
- 默认 `unlimited_maps=true`，地图册不再有默认数量上限。
- 联动 MineTeam：同一非 white 队伍的玩家共享一个地图索引（探索进度）；
  加入/离开队伍时自动把旧索引元数据合并到新索引。新增 `team_share_maps` 配置。
# 1.20-7.15.3

- Minimap now interpolates player position/rotation with partial ticks, removing high-speed jitter.
- Added `J` keybind to toggle the mob radar (entity dots) without editing config.
- Client requests a new atlas window when the player leaves the current window, so far-away travel shows the new area immediately.

