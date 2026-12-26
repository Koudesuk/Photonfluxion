---
navigation:
  title: 光子液化器
  icon: photonfluxion:photon_liquefier
  parent: machines.md
  position: 70
item_ids:
  - photonfluxion:photon_liquefier
---

# 光子液化器

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_liquefier" p:facing="north" />
</GameScene>


把光子束轉換成[液態光子](../liquid_photon.md)，或把液態光子還原成光子。用狀態畫面上的兩個按鈕選擇模式；
切換模式時，儲槽裡的液體會保留。

| 模式 | 輸入 | 輸出 | FE |
| --- | --- | --- | --- |
| 液化(青色) | 光子束，弱光或聚合皆可 | 液態光子 | 2,000 FE/t |
| 還原(金色) | 液態光子 | 供應[光子釋放器](photon_releaser.md)的光子 | 不需要 |

* 兩個方向都會保留 **95%** 的光子，轉換最多 50,000 光子/t。
* 儲槽容量 16,000 mB，FE 緩衝為 40,000 FE，最多接收 4,000 FE/t。
* 手持桶子對它使用，可以裝入或取出液體。
* 放置於一旁的比較器可以讀取儲槽目前儲存的液態光子容量。

## 還原

液化器本身不會發射光子束。請把光子釋放器的**背面**貼在它的輸出面上：釋放器會儲存光子並射出光子束。
貼了多台釋放器時，光子會平均分給它們。

## 輸入面與輸出面

在狀態畫面中點擊紅色十字的面，可以開關該面的**輸入**；點擊藍色十字則是開關**輸出**。這些面會跟著機器一起旋轉。

* 前、後、左、右可以設為輸入，上面與下面不行。液化時接收光子束，還原時接收管線送來的液態光子。
* 任何一面都可以設為輸出。管線從這裡抽出液態光子；還原時，釋放器也接在這裡。
* **推出**按鈕會在液化模式時把液態光子推進輸出面旁的方塊，預設為關閉。

<RecipeFor id="photonfluxion:photon_liquefier" />
