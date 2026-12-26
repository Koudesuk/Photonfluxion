---
navigation:
  title: 光閘
  icon: photonfluxion:optical_shutter
  parent: machines.md
  position: 37
item_ids:
  - photonfluxion:optical_shutter
---

# 光閘

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:optical_shutter" />
</GameScene>


放在光子束路徑上的控制閘門，由紅石控制開關。

* **有紅石訊號**時光圈打開，弱光子束與聚合光子束都能**毫無損耗**地通過。
* **沒有訊號**時光圈關閉，擋下光子束。

## 對準

光閘可以自由轉往任何角度，而且必須正對光子束：即使光閘已經打開，角度太斜或離中心太遠的光子束仍會被擋下。
開口寬半格。

* 放在光子束的路徑上時，會自動對準。
* 狀態畫面的**對準光子束**按鈕可以隨時重新對準。
* 步進按鈕(±15°、±1°、±0.1°)可以手動調整角度。

光子束被擋下時，狀態會說明是只需要轉動光閘，還是光子束根本沒有對到開口；後者請移動光閘或光子束。

<RecipeFor id="photonfluxion:optical_shutter" />
