---
navigation:
  title: 光子釋放器
  icon: photonfluxion:photon_releaser
  parent: machines.md
  position: 80
item_ids:
  - photonfluxion:photon_releaser
---

# 光子釋放器

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_releaser" p:facing="north" />
  <Block id="photonfluxion:photon_releaser" x="2" p:facing="up" />
</GameScene>


把[液態光子](../liquid_photon.md)變成射程 16 格的**弱光子束**，不需要 FE。

鏡頭只會直線向前發射，而且只有鏡頭正對面的**背面**能接收輸入：

* 背面貼著還原模式[光子液化器](photon_liquefier.md)的輸出面時，可直接接收它的光子
* 接收來自任何模組的管線送來的液態光子時，會由釋放器自己還原，損失同樣是 5%。

放置時它會朝向你點擊的方塊的反方向，所以背面一定貼著那個方塊。使用[扳手](../tools/wrench.md)可以自由轉向。

* 輸出最高 **4,000 光子/t**。在狀態畫面把上限調低，液體就能用得更久。
* 最多儲存 100,000 個光子，**只有光子束被接收時**才會消耗光子。

## 紅石

紅石按鈕依序切換：*忽略紅石*、*有訊號時運作*、*無訊號時運作*。停止時不會射出光子束，光子會保留，只要還有空間就能繼續接收輸入。

## 光子束的用途

射出的是弱光子束：必須先經過[光子聚合器](photon_condenser.md)，才能在[光子對撞室](collision_chamber.md)裡對撞。

<RecipeFor id="photonfluxion:photon_releaser" />
