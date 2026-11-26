---
navigation:
  title: 光子錠
  icon: photonfluxion:photonium_ingot
  parent: index.md
  position: 15
item_ids:
  - photonfluxion:inactive_photonium_ingot
  - photonfluxion:photonium_ingot
  - photonfluxion:photonium_block
---

# 光子錠

<Row>
  <ItemImage id="photonfluxion:inactive_photonium_ingot" scale="2" />
  <ItemImage id="photonfluxion:photonium_ingot" scale="2" />
  <ItemImage id="photonfluxion:photonium_block" scale="2" />
</Row>

光子錠是所有光子通量機器的基礎金屬：吸收了光的鐵。

## 1. 未活化光子錠

<RecipesFor id="photonfluxion:inactive_photonium_ingot" />

鐵錠加螢石粉，還沒去過地獄的話也可以用紫水晶碎片代替。光子偵測器與扳手直接使用它合成。

## 2. 用光活化

把未活化光子錠**丟**在強光下的地上，**15 秒**後整疊都會變成光子錠。強光可以是：

* **直射陽光**：露天、白天、沒有下雨；或
* **緊貼亮度 15 的光源**：螢光石、海燈籠、燈籠、岩漿、蕈光體……(光子錠所在位置亮度 14 以上)。

充能時會冒出光點；離開強光的話會重新計算。

想要大量、搭配管線活化，請使用[光子活化器](machines/photon_activator.md)：用一道光子束加上 FE，
每次最多處理 27 個，最快 0.2 秒。

## 3. 光子方塊

<RecipeFor id="photonfluxion:photonium_block" />

由九個光子錠合成，這個方塊可以：

* 發出亮度 15 的光，因此本身就能活化光子錠；
* 對光子收集器而言是更強的光源：光子預算是螢光石的 **5 倍**(見[光子與能量計算](mechanics/calculations.md))；
* 可作為烽火台的底座；
* 每 **2.5 秒**向每一面發出一次短暫的**紅石脈衝**。

預算倍率、脈衝開關與間隔都可在[設定](mechanics/configuration.md)中調整。
