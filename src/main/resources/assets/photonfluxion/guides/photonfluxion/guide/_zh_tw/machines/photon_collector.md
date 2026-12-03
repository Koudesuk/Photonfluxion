---
navigation:
  title: 光子收集器
  icon: photonfluxion:photon_collector
  parent: machines.md
  position: 10
item_ids:
  - photonfluxion:photon_collector
---

# 光子收集器

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_collector" />
</GameScene>

收集器會從周圍的發光方塊收集光子並存入緩衝。每 tick 它會把緩衝內的光子(最多 **4,000 光子/t**)
以**弱光子束**從正面水平直線射出。

## 光源

* 光源是半徑 **4** 格球形範圍內、亮度 **8 以上**的方塊。
* 收集器必須「看得到」光源：中間的不透明完整方塊會擋住它。
* 標籤 `photonfluxion:light_source_blacklist` 內的方塊永遠不算光源。
* 每個光源有固定的光子預算，由所有看得到它的收集器**共享**，所以在同一盞燈旁塞滿收集器並不會讓光變多。
  詳見[計算方式](../mechanics/calculations.md)。

## 狀態畫面

| 欄位 | 意義 |
| --- | --- |
| 光源 | 看得到的光源數；若其他收集器也看得到則顯示「共享」 |
| 收集速率 | 每 tick 存入緩衝的光子數 |
| 緩衝 | 已儲存的光子(最多 5,000) |
| 輸出 | 每 tick 經由光子束送出的光子數 |
| 光子束 | 光子束的終點狀態(已被接收、被阻擋、超出射程……) |

旁邊的比較器會讀取緩衝的填滿程度。

弱光子束射程為 **16** 格，預設不會造成傷害；[光子對撞室](collision_chamber.md)不接受弱光子束，需先經過聚合器。

<RecipeFor id="photonfluxion:photon_collector" />
