---
navigation:
  title: 光子通量
  icon: photonfluxion:photon_condenser
  position: 0
---

# 光子通量

<Row>
  <ItemImage id="photonfluxion:photon_collector" scale="2" />
  <ItemImage id="photonfluxion:photon_condenser" scale="2" />
  <ItemImage id="photonfluxion:mirror" scale="2" />
  <ItemImage id="photonfluxion:collision_chamber" scale="2" />
</Row>

*匯聚光子，凝聚能量。*

光子通量可以把光轉換成能量。每個發光方塊都會釋放出光子；機器會收集光子、將它們聚成光子束、
用反射鏡引導光子束，最後讓光子束互相對撞，釋放出 Forge Energy(FE)。

## 能量鏈

所有機器都以[光子錠](photonium.md)製作，也就是被光活化的鐵。

1. [光子收集器](machines/photon_collector.md)：收集附近光源的光子，發射**弱光子束**。
2. [光子聚合器](machines/photon_condenser.md)：把射入的光子束合併成一道可轉向的**聚合光子束**。
3. [光學反射鏡](machines/mirror.md)：把光子束轉往任何方向。
4. [光子對撞室](machines/collision_chamber.md)：讓兩道以上的聚合光子束對撞並產生 **FE**。

光路建好之後，[光子活化器](machines/photon_activator.md)可以用一道光子束加上 FE，搭配管線大量活化光子錠，也能製作讓光子束無損穿過的[光學玻璃](optical_glass.md)。想調校整座發電系統時，
[光子分析儀](machines/photon_analyzer.md)會以 3D 顯示一座光子對撞室與所有供應它的機器及各項數據，並能在同一個畫面直接調整。

## 光的更多用途

* 儲存光子：[光子液化器](machines/photon_liquefier.md)把光子束變成可以存進儲槽、用管線輸送的
[液態光子](liquid_photon.md)，[光子釋放器](machines/photon_releaser.md)再把它變回光子束。
* 使用紅石控制光子束通過：[光閘](machines/optical_shutter.md)。
* 把光子束送到任何地方：[糾纏鏡](machines/entangled_mirror.md)。
* 走在光上：[硬光投影器](machines/hard_light_projector.md)。
* 搭乘光子束旅行：[乘光台](machines/photon_rider.md)，搭配[乘光台控制器](machines/photon_rider_controller.md)選擇站點。

## 工具

光子束是看不見的。手持[光子偵測器](tools/photon_detector.md)即可看見光子束，它也能幫你自動調整反射鏡。
[扳手](tools/wrench.md)可以旋轉機器，或不破壞地直接收回機器。

## 接下來

* [新手入門](getting_started.md)：一步步做出第一套發電設施。
* [光子束](mechanics/beams.md)：射程、障礙物、反射與危險性。
* [光子與能量計算](mechanics/calculations.md)：實際能得到多少，附計算範例。
* [設定與相容性](mechanics/configuration.md)。
