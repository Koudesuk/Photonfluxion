---
navigation:
  title: 硬光投影器
  icon: photonfluxion:hard_light_projector
  parent: machines.md
  position: 90
item_ids:
  - photonfluxion:hard_light_projector
---

# 硬光投影器

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:hard_light_projector" p:facing="north" />
</GameScene>


在鏡頭前方鋪出一條硬光道路，玩家與生物都能走在上面。它只需要[液態光子](../liquid_photon.md)與 FE。

* 路面寬 3 格，最長 **32 格**。
* 道路會沿著「從鏡頭射出的光子束」會走的路徑鋪設：[光學反射鏡](mirror.md)可以讓它左右轉彎或上下傾斜。
  斜坡會變成可以行走的階梯，每面反射鏡周圍也會鋪出平台。
* 手持[光子偵測器](../tools/photon_detector.md)就能預覽道路的路線，投影器還沒有資源可以運作時也看得到。
  它也能幫你對準沿途的反射鏡，最後一面可以指向任意方塊。
* 只會鋪在空氣中，已存在的任何建築物都不會被它取代。在領地內，只會鋪在投影器擁有者可以建造的位置。
* 會減輕掉落在路面上受到的傷害。

## 運作需求

| | 消耗 | 緩衝 |
| --- | --- | --- |
| 液態光子 | 每格路面每秒 1 mB | 16,000 mB |
| FE | 80 FE/t，與路面長度無關 | 10,000 FE，最多接收 1,000 FE/t |

兩者都足夠運作一秒時，投影器才會啟動。

在狀態畫面中可以分別選擇哪些面接收**液態光子**、哪些面接收 **FE**：除了正面以外都可以。也可以用桶子裝入。

## 紅石

紅石按鈕依序切換：*忽略紅石*、*有訊號時運作*、*無訊號時運作*。可以只在有人需要時才鋪出橋，用完再收起來。

<RecipeFor id="photonfluxion:hard_light_projector" />
