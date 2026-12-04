---
navigation:
  title: 扳手
  icon: photonfluxion:wrench
  parent: tools.md
  position: 20
item_ids:
  - photonfluxion:wrench
---

# 扳手

<ItemImage id="photonfluxion:wrench" scale="3" />

* **右鍵點擊任意機器**：旋轉機器。收集器會順時針轉 90°；聚合器的輸出口會先在四個水平方向間順時針轉 90°，
  接著朝上、再朝下；反射鏡的底座會移到下一個面。光子對撞室無法旋轉，因此會改為開啟它的狀態畫面。
* **Shift+右鍵任意機器**：直接收回到物品欄。角度、設定、緩衝的光子與儲存的能量都會保留，重新放置時恢復。
* **手持**(任一手)：[光子收集器](../machines/photon_collector.md)使用的每個光源都會加上外框，並以直線連到使用它的收集器，
  隔著牆也看得到。**黃色**代表只有一台收集器使用。**藍色**代表多台收集器共用它的預算，每台分到的會變少。
  沒有外框的光源代表沒有任何收集器用到它(太遠、太暗或被擋住)。可以用來規劃更好的配置。
  開啟 Iris 光影時，外框與連線不會穿牆顯示。

扳手屬於 `c:tools/wrench` 標籤：其他模組的扳手可以操作光子通量的機器，這把扳手也能操作支援此標籤的其他模組機器。

<RecipeFor id="photonfluxion:wrench" />
