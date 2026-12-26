---
navigation:
  title: 光子聚合器
  icon: photonfluxion:photon_condenser
  parent: machines.md
  position: 20
item_ids:
  - photonfluxion:photon_condenser
---

# 光子聚合器

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_condenser" />
  <Block id="photonfluxion:photon_condenser" x="2" p:facing="up" />
</GameScene>

球形的聚合器會把從**輸出口以外任何方向**射入的光子束合併成一道**聚合光子束**，
由可轉向的輸出口射出。

* 放置時輸出口會朝向**你看的方向**，也可以朝上或朝下。想讓輸出口水平朝前，放置時請平視前方。
  之後也可以用[扳手](../tools/wrench.md)轉向。
* 輸出 = 輸入的 90%；輸入上限為 **50,000 光子/t**。
* 以輸出口為中心，水平角與俯仰角各可轉動 **±30°**。可用狀態畫面的步進按鈕(±15°、±1°、±0.1°)，
  或手持[光子偵測器](../tools/photon_detector.md)Shift+右鍵點擊聚合器，再右鍵點擊目標，就會自動對準。
* 射到輸出口的光子束會被擋下。

## FE 為選用

| 模式 | 光子束射程 | 消耗 |
| --- | --- | --- |
| 未供電 | 12 格 | 無 |
| 已供電 | 48 格 | 發射時 20 FE/t |

除了輸出口以外的每一面都可以輸入 FE(最多 1,000 FE/t，儲存 20,000 FE)。狀態畫面的能量槽會顯示儲存量，
滑鼠移上去可看詳細資訊。

## 紅石

紅石按鈕依序切換：*忽略紅石*、*有訊號時運作*、*無訊號時運作*。

<RecipeFor id="photonfluxion:photon_condenser" />
