---
navigation:
  title: 液態光子
  icon: photonfluxion:liquid_photon_bucket
  parent: index.md
  position: 17
item_ids:
  - photonfluxion:liquid_photon_bucket
---

# 液態光子

<Row>
  <ItemImage id="photonfluxion:liquid_photon_bucket" scale="2" />
</Row>

可以存進儲槽、用管線輸送的光子。**1 mB 含有 100 個光子**，所以一桶就是 100,000 個。

1. [光子液化器](machines/photon_liquefier.md)消耗 FE，把光子束轉換成液態光子。
2. [光子釋放器](machines/photon_releaser.md)可以在需要的地方把它變回光子束
3. [硬光投影器](machines/hard_light_projector.md)可以用它鋪出實體道路。

沒有任何步驟能憑空產生光子：每次轉換都會損失一部分，請見[光子與能量計算](mechanics/calculations.md)。

## 倒在世界中

液態光子無法留在外面。從桶子倒出來後會慢慢下沉、變暗，5 秒後完全消散。它不會流動擴散，
也無法用桶子裝回來：**那些光子就此損失**。

碰到它的玩家與生物會獲得**一分鐘的發光與夜視效果**。
