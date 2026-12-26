---
navigation:
  title: 乘光台控制器
  icon: photonfluxion:photon_rider_controller
  parent: machines.md
  position: 110
item_ids:
  - photonfluxion:photon_rider_controller
---

# 乘光台控制器

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_rider_controller" p:facing="north" />
</GameScene>


把[乘光台](photon_rider.md)變成一個站點：替它取名，並指定乘客要前往哪裡。放置時必須**緊貼乘光台**，螢幕會面向你。

* **站名**：最多 32 個字元，會顯示在其他車站的清單上。
* **目的地**：光子束通往的所有乘光台，由近到遠排列並附上距離。乘客會走最短的路線直達，中途不停靠；選擇**下一站(自動)** 時，和沒有控制器時的行為相同。
* **排序**：開啟另一個畫面，自訂站點的順序。可以直接拖曳，或按每一列右側的箭頭移動；按**由近到遠**即可還原。
  同一個維度中的所有控制器共用這份順序。
* **出發**：送出台上所有人。給控制器或乘光台一個紅石脈衝也有同樣效果。

目的地會一直保留，直到你更改它。如果已經沒有光子束通往目的地，所有人都會留在台上，並顯示在狀態中。

* 同一座乘光台旁可以放多台控制器，各自設定不同的目的地。給哪一台紅石脈衝，就前往那一台設定的目的地。
  直接給乘光台脈衝時只會依照其中一台，所以這種情況請改用控制器。
* 只能**順著**光子束前進。後方的車站只有在另有光子束通回去時，才會出現在清單上。
* 用扳手收回控制器時會保留目的地；站名則留在乘光台上。
* 移除控制器後，乘光台會恢復預設值。

## 用電腦控制

安裝 CC: Tweaked 後，控制器是一台周邊設備，類型為 `photonfluxion_rider_controller`：

| 函式 | 功能 |
| --- | --- |
| `getStations()` | 所有可抵達的車站：`x`、`y`、`z`、`name`、`distance` |
| `getStationName()`、`setStationName(name)` | 這一站的站名 |
| `getDestination()` | 目的地；前往下一站時為 `nil` |
| `setDestination(name)`、`setDestination(x, y, z)` | 前往最近一座同名的車站，或位於該座標的車站 |
| `clearDestination()` | 前往下一站 |
| `getRiders()` | 台上的玩家數量 |
| `depart()` | 送出所有人，並回傳出發的人數 |

Lua 程式無法使用中文字元，站名是中文時請改用座標指定。

<RecipeFor id="photonfluxion:photon_rider_controller" />
