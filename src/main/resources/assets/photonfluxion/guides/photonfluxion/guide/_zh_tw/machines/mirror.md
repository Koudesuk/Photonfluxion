---
navigation:
  title: 光學反射鏡
  icon: photonfluxion:mirror
  parent: machines.md
  position: 30
item_ids:
  - photonfluxion:mirror
---

# 光學反射鏡

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:mirror" />
  <Block id="photonfluxion:mirror" x="2" p:facing="north" />
</GameScene>

反射鏡會反射射到鏡面正面的光子束，背面則會擋下光子束。底座會貼在你點擊的那一面，因此可以裝在地板、牆壁或天花板上。
相對於底座，它可以自由轉動水平角，俯仰角可傾斜 ±90°。

* 每次反射損失 **5%** 光通量。
* 一道光子束最多反射 **8** 次。
* 反射後的路徑長度同樣會消耗光子束射程。

## 調整角度

* 狀態畫面：水平角與俯仰角各有 ±15°、±1°、±0.1° 的步進按鈕，以及重設。
* [光子偵測器](../tools/photon_detector.md)：手持時右鍵點擊反射鏡以綁定，並右鍵點擊光子束來源，再Shift+右鍵點擊目標。反射鏡會自動對準；
  無法對準時會告訴你原因。
* 電腦(CC: Tweaked)：`setAngles(yaw, pitch)`。

<RecipeFor id="photonfluxion:mirror" />
